package com.wkclz.micro.report.helper;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表 SQL 执行引擎单元测试
 * 动态 SQL 通过 mock SqlSession + 真实 Configuration（XMLMapperBuilder 注册 MappedStatement）覆盖各分支
 */
@ExtendWith(MockitoExtension.class)
class ReportSqlHelperTest {

    @Mock
    private SqlSession sqlSession;

    @InjectMocks
    private ReportSqlHelper reportSqlHelper;

    @BeforeEach
    void setUp() {
        // registerSql 依赖真实 Configuration 完成动态 XML 注册；部分用例不触发注册，使用 lenient
        lenient().when(sqlSession.getConfiguration()).thenReturn(new Configuration());
    }

    // ---------- isPureSelect ----------

    @Test
    void isPureSelectShouldReturnFalseForBlank() {
        assertFalse(reportSqlHelper.isPureSelect(null));
        assertFalse(reportSqlHelper.isPureSelect("   "));
    }

    @Test
    void isPureSelectShouldReturnTrueForSelect() {
        assertTrue(reportSqlHelper.isPureSelect("SELECT id, name FROM t_user"));
    }

    @Test
    void isPureSelectShouldReturnTrueForDynamicTagsSql() {
        // 覆盖 cleanMyBatisTags 的 CDATA 提取、XML 实体还原、<where>/<if> 标签移除与 #{} 占位替换
        String sql = "<![CDATA[SELECT user_name FROM t_user &lt;where&gt;"
            + "<if test=\"name != null\"> name = #{name}</if>]]></CDATA>";
        assertTrue(reportSqlHelper.isPureSelect(sql));
    }

    @Test
    void isPureSelectShouldReturnFalseForNonSelect() {
        assertFalse(reportSqlHelper.isPureSelect("UPDATE t_user SET name = 'a'"));
        assertFalse(reportSqlHelper.isPureSelect("SELECT 1; DELETE FROM t_user"));
    }

    @Test
    void isPureSelectShouldReturnFalseForInvalidSql() {
        assertFalse(reportSqlHelper.isPureSelect("SELEC ~~~ FROM"));
    }

    // ---------- sql2Params ----------

    @Test
    void sql2ParamsShouldReturnEmptyForBlank() {
        assertTrue(reportSqlHelper.sql2Params(null).isEmpty());
        assertTrue(reportSqlHelper.sql2Params("  ").isEmpty());
    }

    @Test
    void sql2ParamsShouldExtractAndDeduplicate() {
        String sql = "SELECT * FROM t WHERE a = #{name} AND b = #{name} AND c = #{item.field} "
            + "AND d = #{current} AND e = #{size} AND f = #{offset} "
            + "<foreach collection=\"ids\">#{item.id}</foreach>";
        List<String> params = reportSqlHelper.sql2Params(sql);
        // 属性访问取根对象、分页内置参数移除、collection 提取、重复去重
        assertEquals(List.of("name", "item", "ids"), params);
    }

    // ---------- sql2Results ----------

    @Test
    void sql2ResultsShouldReturnEmptyForBlank() {
        assertTrue(reportSqlHelper.sql2Results(null).isEmpty());
        assertTrue(reportSqlHelper.sql2Results("  ").isEmpty());
    }

    @Test
    void sql2ResultsShouldReturnEmptyForNonSelect() {
        assertTrue(reportSqlHelper.sql2Results("UPDATE t_user SET name = 'a'").isEmpty());
    }

    @Test
    void sql2ResultsShouldReturnEmptyForInvalidSql() {
        assertTrue(reportSqlHelper.sql2Results("SELEC ~~~ FROM").isEmpty());
    }

    @Test
    void sql2ResultsShouldReturnEmptyForNonPlainSelect() {
        assertTrue(reportSqlHelper.sql2Results("SELECT a FROM t1 UNION SELECT b FROM t2").isEmpty());
    }

    @Test
    void sql2ResultsShouldExtractAliasAndColumnNames() {
        String sql = "SELECT u.user_name AS userName, age, t.score, `nick_name`, \"real_name\", *, 1 + 1 FROM t_user u";
        List<String> columns = reportSqlHelper.sql2Results(sql);
        // 别名取别名；普通列取最后一段；反引号/双引号剥离；* 跳过；表达式按原样返回
        assertEquals(List.of("userName", "age", "score", "nick_name", "real_name", "1 + 1"), columns);
    }

    // ---------- selectList ----------

    @Test
    void selectListShouldReturnResultAsIsWithoutCamel() {
        List<LinkedHashMap<String, Object>> rows = List.of(row("user_name", "tom"));
        doReturn(rows).when(sqlSession).selectList(anyString(), any());

        List<LinkedHashMap<String, Object>> result = reportSqlHelper.selectList("SELECT user_name FROM t", null, false);

        assertEquals(rows, result);
    }

    @Test
    void selectListShouldConvertKeysToCamel() {
        doReturn(List.of(row("user_name", "tom"), row("plain", 1))).when(sqlSession).selectList(anyString(), any());

        List<LinkedHashMap<String, Object>> result = reportSqlHelper.selectList("SELECT user_name, plain FROM t", null, true);

        assertEquals(2, result.size());
        assertTrue(result.get(0).containsKey("userName"));
        // 无下划线的 key 保持原样
        assertTrue(result.get(1).containsKey("plain"));
    }

    @Test
    void selectListShouldReturnEmptyWhenResultNull() {
        doReturn(null).when(sqlSession).selectList(anyString(), any());

        assertTrue(reportSqlHelper.selectList("SELECT 1", null, false).isEmpty());
    }

    @Test
    void selectListShouldReuseRegisteredStatement() {
        // 同一 SQL 二次执行命中 hasStatement 缓存分支，不再重复注册
        doReturn(List.of(row("a", 1))).when(sqlSession).selectList(anyString(), any());

        reportSqlHelper.selectList("SELECT a FROM t", null, false);
        reportSqlHelper.selectList("SELECT a FROM t", null, false);
        List<LinkedHashMap<String, Object>> result = reportSqlHelper.selectList("SELECT a FROM t", null, false);

        assertEquals(1, result.size());
        verify(sqlSession, times(3)).selectList(anyString(), any());
    }

    // ---------- selectPage ----------

    @Test
    void selectPageShouldUseCustomCountSql() {
        Map<String, Object> countRow = new LinkedHashMap<>();
        countRow.put("cnt", 5L);
        doReturn(List.of(countRow), List.of(row("id", 1))).when(sqlSession).selectList(anyString(), any());

        PageData<LinkedHashMap<String, Object>> page = reportSqlHelper.selectPage(
            "SELECT id FROM t", null, "SELECT COUNT(*) AS cnt FROM t", 2, 5, false);

        assertEquals(5L, page.getTotal());
        assertEquals(1, page.getRecords().size());
    }

    @Test
    void selectPageShouldNormalizeCurrentAndSize() {
        // current/size 为 null 或小于 1 时回退默认值 1/10
        when(sqlSession.selectList(anyString(), any())).thenReturn(List.of(), List.of());

        PageData<LinkedHashMap<String, Object>> page = reportSqlHelper.selectPage(
            "SELECT id FROM t", null, null, 0, 0, false);

        assertNotNull(page);
        assertEquals(0, page.getTotal());
    }

    @Test
    void selectPageShouldUseAutoCountSql() {
        // countSql 为空时自动生成 COUNT SQL
        doReturn(List.of(countRow(3L)), List.of(row("id", 1))).when(sqlSession).selectList(anyString(), any());

        PageData<LinkedHashMap<String, Object>> page = reportSqlHelper.selectPage(
            "SELECT id FROM t ORDER BY id", null, null, 1, 10, false);

        assertEquals(3L, page.getTotal());
    }

    @Test
    void selectPageShouldSkipCountWhenNoFromClause() {
        // 无 FROM 的 SQL 无法生成自动 COUNT，total 保持 0
        doReturn(List.of(row("id", 1))).when(sqlSession).selectList(anyString(), any());

        PageData<LinkedHashMap<String, Object>> page = reportSqlHelper.selectPage("SELECT 1", null, null, 1, 10, false);

        assertEquals(0L, page.getTotal());
        assertEquals(1, page.getRecords().size());
    }

    @Test
    void selectPageShouldConvertToCamelAndHandleNullData() {
        doReturn(List.of(countRow(1L)), null).when(sqlSession).selectList(anyString(), any());

        PageData<LinkedHashMap<String, Object>> page = reportSqlHelper.selectPage(
            "SELECT user_name FROM t", null, null, 1, 10, true);

        assertEquals(0, page.getRecords().size());
    }

    @Test
    void selectPageShouldConvertRowsToCamel() {
        // 数据行非 null 且 toCamel=true 时执行 key 驼峰转换
        doReturn(List.of(countRow(1L)), List.of(row("user_name", "tom"))).when(sqlSession).selectList(anyString(), any());

        PageData<LinkedHashMap<String, Object>> page = reportSqlHelper.selectPage(
            "SELECT user_name FROM t", null, null, 1, 10, true);

        assertEquals(1, page.getRecords().size());
        assertTrue(page.getRecords().get(0).containsKey("userName"));
    }

    // ---------- sqlExecutor ----------

    @Test
    void sqlExecutorShouldRejectNonSelect() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> reportSqlHelper.sqlExecutor("LIST", "DELETE FROM t", null, false, null, null, null));
        assertEquals("仅允许SELECT查询语句", ex.getMessage());
    }

    @Test
    void sqlExecutorShouldReturnNullForEmptyObjectResult() {
        doReturn(List.of()).when(sqlSession).selectList(anyString(), any());

        assertNull(reportSqlHelper.sqlExecutor("OBJECT", "SELECT a FROM t", null, false, null, null, null));
    }

    @Test
    void sqlExecutorShouldRejectMultiRowObjectResult() {
        doReturn(List.of(row("a", 1), row("a", 2))).when(sqlSession).selectList(anyString(), any());

        ValidationException ex = assertThrows(ValidationException.class,
            () -> reportSqlHelper.sqlExecutor("OBJECT", "SELECT a FROM t", null, false, null, null, null));
        assertEquals("OBJECT类型查询结果超过一条，请检查SQL", ex.getMessage());
    }

    @Test
    void sqlExecutorShouldReturnSingleRowForObject() {
        LinkedHashMap<String, Object> row = row("user_name", "tom");
        doReturn(List.of(row)).when(sqlSession).selectList(anyString(), any());

        Object result = reportSqlHelper.sqlExecutor("OBJECT", "SELECT user_name FROM t", null, true, null, null, null);

        assertTrue(result instanceof LinkedHashMap);
        assertTrue(((LinkedHashMap<String, Object>) result).containsKey("userName"));
    }

    @Test
    void sqlExecutorShouldReturnListForListType() {
        doReturn(List.of(row("a", 1))).when(sqlSession).selectList(anyString(), any());

        Object result = reportSqlHelper.sqlExecutor("LIST", "SELECT a FROM t", null, false, null, null, null);

        assertTrue(result instanceof List);
        assertEquals(1, ((List<?>) result).size());
    }

    @Test
    void sqlExecutorShouldReturnPageDataForPageType() {
        doReturn(List.of(countRow(1L)), List.of(row("a", 1))).when(sqlSession).selectList(anyString(), any());

        Object result = reportSqlHelper.sqlExecutor("PAGE", "SELECT a FROM t", null, false, null, 1, 10);

        assertTrue(result instanceof PageData);
    }

    @Test
    void sqlExecutorShouldRejectUnknownResultType() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> reportSqlHelper.sqlExecutor("MAP", "SELECT a FROM t", null, false, null, null, null));
        assertEquals("不支持的返回值类型: MAP", ex.getMessage());
    }

    // ---------- registerSql 异常分支 ----------

    @Test
    void selectListShouldThrowWhenXmlParseFailed() {
        // SQL 含未转义 & 导致 mapper XML 解析失败，且 statement 未注册成功时抛出运行时异常（selectList 不会被触达）
        lenient().when(sqlSession.selectList(anyString(), any())).thenThrow(new IllegalStateException("never reached"));

        assertThrows(RuntimeException.class,
            () -> reportSqlHelper.selectList("SELECT '&' AS a FROM t", new HashMap<>(), false));
    }

    // ---------- 测试数据 ----------

    private LinkedHashMap<String, Object> row(String key, Object value) {
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        row.put(key, value);
        return row;
    }

    private LinkedHashMap<String, Object> countRow(Object count) {
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        row.put("COUNT(*)", count);
        return row;
    }

}
