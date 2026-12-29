package com.wkclz.micro.dbview.service;

import com.wkclz.micro.dbview.bean.dto.ColumnInfo;
import com.wkclz.micro.dbview.bean.dto.IndexInfo;
import com.wkclz.micro.dbview.bean.dto.TableDetail;
import com.wkclz.micro.dbview.bean.dto.TableInfo;
import com.wkclz.micro.dbview.config.DbviewConfig;
import com.wkclz.redis.helper.RedisHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 元数据服务单元测试（mock ConnectionService + JDBC Connection/Statement/ResultSet，不连真库）。
 * 连接层经 mock DbviewConnectionService.execute 拦截回调并应用到 mock 连接，模拟 DsApi 路由后执行。
 * 覆盖：schemas/tables/columns/indexes/ddl 查询与缓存、表详情聚合、缓存刷新、SQL 异常分支
 */
@ExtendWith(MockitoExtension.class)
class DbviewMetadataServiceTest {

    private static final String DS = "ds_x";

    @Mock
    private DbviewConnectionService connectionService;

    @Mock
    private DbviewConfig dbviewConfig;

    @Mock
    private RedisHelper redisHelper;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    private DbviewMetadataService service;

    @BeforeEach
    void setUp() {
        service = new DbviewMetadataService();
        ReflectionTestUtils.setField(service, "connectionService", connectionService);
        ReflectionTestUtils.setField(service, "dbviewConfig", dbviewConfig);
        ReflectionTestUtils.setField(service, "redisHelper", redisHelper);
        ReflectionTestUtils.setField(service, "redisTemplate", redisTemplate);
    }

    /**
     * 拦截 execute 回调并应用到 mock 连接，模拟路由作用域内的 JDBC 执行
     */
    private void stubExecute(Connection conn) {
        when(connectionService.execute(anyString(), any())).thenAnswer(inv -> {
            DbviewConnectionService.ThrowingFunction<Connection, Object> action = inv.getArgument(1);
            return action.apply(conn);
        });
    }

    private Connection connectionReturningPreparedResultSet(ResultSet rs) throws SQLException {
        Connection conn = mock(Connection.class);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeQuery()).thenReturn(rs);
        return conn;
    }

    private ResultSet resultSetOf(int rows) throws SQLException {
        ResultSet rs = mock(ResultSet.class);
        when(rs.next()).thenReturn(rows >= 1, rows >= 2, false);
        return rs;
    }

    // ===== schemas =====

    @Test
    void getSchemasShouldReturnCachedList() {
        when(redisHelper.get("dbview:metadata:ds_x:schemas")).thenReturn(List.of("cached_db"));
        assertEquals(List.of("cached_db"), service.getSchemas(DS));
        verify(connectionService, never()).execute(anyString(), any());
    }

    @Test
    void getSchemasShouldQueryAndCache() throws SQLException {
        when(dbviewConfig.getMetadataCacheTtl()).thenReturn(300);
        when(redisHelper.get("dbview:metadata:ds_x:schemas")).thenReturn(null);

        ResultSet rs = resultSetOf(2);
        when(rs.getString(1)).thenReturn("db1", "db2");
        Statement stmt = mock(Statement.class);
        when(stmt.executeQuery(anyString())).thenReturn(rs);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        assertEquals(List.of("db1", "db2"), service.getSchemas(DS));
        verify(redisHelper).set(eq("dbview:metadata:ds_x:schemas"), eq(List.of("db1", "db2")), eq(300L), any());
    }

    @Test
    void getSchemasShouldWrapSQLException() throws SQLException {
        when(redisHelper.get(anyString())).thenReturn(null);

        Statement stmt = mock(Statement.class);
        when(stmt.executeQuery(anyString())).thenThrow(new SQLException("conn broken"));
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        assertThrows(Exception.class, () -> service.getSchemas(DS));
    }

    @Test
    void getTablesShouldReturnCachedList() {
        when(redisHelper.get("dbview:metadata:ds_x:tables:demo")).thenReturn(List.of(new TableInfo()));
        assertEquals(1, service.getTables(DS, "demo").size());
        verify(connectionService, never()).execute(anyString(), any());
    }

    @Test
    void getTablesShouldQueryInformationSchema() throws SQLException {
        when(dbviewConfig.getMetadataCacheTtl()).thenReturn(300);
        when(redisHelper.get(anyString())).thenReturn(null);

        ResultSet rs = resultSetOf(2);
        when(rs.getString("TABLE_NAME")).thenReturn("t1", "t2");
        when(rs.getString("TABLE_COMMENT")).thenReturn("表1", "表2");
        when(rs.getString("ENGINE")).thenReturn("InnoDB");
        when(rs.getLong("TABLE_ROWS")).thenReturn(10L, 20L);
        when(rs.getLong("DATA_LENGTH")).thenReturn(100L, 200L);
        when(rs.getString("CREATE_TIME")).thenReturn("2026-01-01", null);
        when(rs.getString("UPDATE_TIME")).thenReturn(null, "2026-02-02");
        Connection conn = connectionReturningPreparedResultSet(rs);
        stubExecute(conn);

        List<TableInfo> tables = service.getTables(DS, "demo");
        assertEquals(2, tables.size());
        assertEquals("t1", tables.get(0).getTableName());
        assertEquals("表1", tables.get(0).getTableComment());
        assertEquals("InnoDB", tables.get(0).getEngine());
        assertEquals(10L, tables.get(0).getTableRows());
        assertEquals(100L, tables.get(0).getDataLength());
        assertEquals("2026-01-01", tables.get(0).getCreateTime());
        assertNull(tables.get(0).getUpdateTime());
        assertEquals("t2", tables.get(1).getTableName());
        assertEquals(20L, tables.get(1).getTableRows());
        assertEquals("2026-02-02", tables.get(1).getUpdateTime());
        verify(redisHelper).set(eq("dbview:metadata:ds_x:tables:demo"), any(), eq(300L), any());
    }

    @Test
    void getTablesShouldFallbackToCatalogWhenSchemaBlank() throws SQLException {
        when(dbviewConfig.getMetadataCacheTtl()).thenReturn(300);
        when(redisHelper.get(anyString())).thenReturn(null);

        ResultSet rs = resultSetOf(0);
        Connection conn = connectionReturningPreparedResultSet(rs);
        when(conn.getCatalog()).thenReturn("fallback");
        stubExecute(conn);

        assertTrue(service.getTables(DS, null).isEmpty());
        verify(conn, org.mockito.Mockito.atLeastOnce()).getCatalog();
    }

    // ===== columns =====

    @Test
    void getColumnsShouldMapMetadataFields() throws SQLException {
        when(dbviewConfig.getMetadataCacheTtl()).thenReturn(300);
        when(redisHelper.get(anyString())).thenReturn(null);

        ResultSet rs = resultSetOf(2);
        when(rs.getString("TABLE_NAME")).thenReturn("t1");
        when(rs.getString("COLUMN_NAME")).thenReturn("id", "name");
        when(rs.getString("COLUMN_TYPE")).thenReturn("bigint", "varchar(64)");
        when(rs.getString("COLUMN_COMMENT")).thenReturn("主键", "姓名");
        when(rs.getString("IS_NULLABLE")).thenReturn("NO", "YES");
        when(rs.getString("COLUMN_DEFAULT")).thenReturn(null, "张三");
        when(rs.getString("COLUMN_KEY")).thenReturn("PRI", "");
        when(rs.getInt("ORDINAL_POSITION")).thenReturn(1, 2);
        when(rs.getString("EXTRA")).thenReturn("auto_increment", "");
        Connection conn = connectionReturningPreparedResultSet(rs);
        stubExecute(conn);

        List<ColumnInfo> columns = service.getColumns(DS, "demo", "t1");
        assertEquals(2, columns.size());
        assertEquals("id", columns.get(0).getColumnName());
        assertEquals("bigint", columns.get(0).getColumnType());
        assertTrue(columns.get(0).getIsPrimaryKey());
        assertEquals(Boolean.FALSE, columns.get(0).getNullable());
        assertNull(columns.get(0).getDefaultValue());
        assertEquals(1, columns.get(0).getOrdinalPosition());
        assertEquals("auto_increment", columns.get(0).getExtra());
        assertEquals("name", columns.get(1).getColumnName());
        assertEquals(Boolean.TRUE, columns.get(1).getNullable());
        assertEquals("张三", columns.get(1).getDefaultValue());
        assertEquals(2, columns.get(1).getOrdinalPosition());
    }

    @Test
    void getColumnsShouldReturnCachedList() {
        when(redisHelper.get("dbview:metadata:ds_x:columns:demo:t1")).thenReturn(List.of(new ColumnInfo()));
        assertEquals(1, service.getColumns(DS, "demo", "t1").size());
        verify(connectionService, never()).execute(anyString(), any());
    }

    // ===== indexes =====

    @Test
    void getIndexesShouldMapShowIndexResult() throws SQLException {
        when(dbviewConfig.getMetadataCacheTtl()).thenReturn(300);
        when(redisHelper.get(anyString())).thenReturn(null);

        ResultSet rs = resultSetOf(2);
        when(rs.getString("Key_name")).thenReturn("PRIMARY", "idx_code");
        when(rs.getString("Column_name")).thenReturn("id", "code");
        when(rs.getInt("Non_unique")).thenReturn(0, 1);
        when(rs.getString("Index_type")).thenReturn("BTREE");
        when(rs.getString("Index_comment")).thenReturn("", "备注");
        when(rs.getInt("Seq_in_index")).thenReturn(1, 1);
        Statement stmt = mock(Statement.class);
        when(stmt.executeQuery(anyString())).thenReturn(rs);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        List<IndexInfo> indexes = service.getIndexes(DS, "demo", "t1");
        assertEquals(2, indexes.size());
        assertEquals("PRIMARY", indexes.get(0).getIndexName());
        assertEquals(Boolean.FALSE, indexes.get(0).getNonUnique());
        assertEquals("id", indexes.get(0).getColumnName());
        assertEquals("BTREE", indexes.get(0).getIndexType());
        assertEquals(1, indexes.get(0).getSeqInIndex());
        assertEquals("idx_code", indexes.get(1).getIndexName());
        assertEquals(Boolean.TRUE, indexes.get(1).getNonUnique());
        assertEquals("备注", indexes.get(1).getComment());
    }

    @Test
    void getIndexesShouldReturnCachedList() {
        when(redisHelper.get("dbview:metadata:ds_x:indexes:demo:t1")).thenReturn(List.of(new IndexInfo()));
        assertEquals(1, service.getIndexes(DS, "demo", "t1").size());
        verify(connectionService, never()).execute(anyString(), any());
    }

    // ===== ddl =====

    @Test
    void getTableDdlShouldReturnCachedDdl() {
        when(redisHelper.get("dbview:metadata:ds_x:ddl:demo:t1")).thenReturn("CREATE TABLE t1");
        assertEquals("CREATE TABLE t1", service.getTableDdl(DS, "demo", "t1"));
        verify(connectionService, never()).execute(anyString(), any());
    }

    @Test
    void getTableDdlShouldQueryAndCacheWhenFound() throws SQLException {
        when(dbviewConfig.getMetadataCacheTtl()).thenReturn(300);
        when(redisHelper.get(anyString())).thenReturn(null);

        ResultSet rs = mock(ResultSet.class);
        when(rs.next()).thenReturn(true);
        when(rs.getString(2)).thenReturn("CREATE TABLE `t1` (`id` bigint NOT NULL)");
        Statement stmt = mock(Statement.class);
        when(stmt.executeQuery(anyString())).thenReturn(rs);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        String ddl = service.getTableDdl(DS, "demo", "t1");
        assertTrue(ddl.startsWith("CREATE TABLE"));
        verify(redisHelper).set(eq("dbview:metadata:ds_x:ddl:demo:t1"), eq(ddl), eq(300L), any());
    }

    @Test
    void getTableDdlShouldReturnNullWhenRowAbsent() throws SQLException {
        when(redisHelper.get(anyString())).thenReturn(null);

        ResultSet rs = mock(ResultSet.class);
        when(rs.next()).thenReturn(false);
        Statement stmt = mock(Statement.class);
        when(stmt.executeQuery(anyString())).thenReturn(rs);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        assertNull(service.getTableDdl(DS, "demo", "t1"));
        verify(redisHelper, never()).set(anyString(), any(), ArgumentMatchers.anyLong(), any());
    }

    // ===== 表详情 =====

    @Test
    void getTableDetailShouldAssembleAllParts() {
        DbviewMetadataService spyService = org.mockito.Mockito.spy(service);
        TableInfo tableInfo = new TableInfo();
        tableInfo.setTableName("t1");
        ColumnInfo column = new ColumnInfo();
        column.setColumnName("id");
        IndexInfo index = new IndexInfo();
        index.setIndexName("PRIMARY");
        doReturn(List.of(tableInfo)).when(spyService).getTables(DS, "demo");
        doReturn(List.of(column)).when(spyService).getColumns(DS, "demo", "t1");
        doReturn(List.of(index)).when(spyService).getIndexes(DS, "demo", "t1");
        doReturn("CREATE TABLE t1").when(spyService).getTableDdl(DS, "demo", "t1");

        TableDetail detail = spyService.getTableDetail(DS, "demo", "t1");
        assertNotNull(detail.getTableInfo());
        assertEquals("t1", detail.getTableInfo().getTableName());
        assertEquals(1, detail.getColumns().size());
        assertEquals(1, detail.getIndexes().size());
        assertEquals("CREATE TABLE t1", detail.getDdl());
    }

    @Test
    void getTableDetailShouldKeepNullWhenTableNotMatched() {
        DbviewMetadataService spyService = org.mockito.Mockito.spy(service);
        doReturn(List.of()).when(spyService).getTables(DS, "demo");
        doReturn(List.of()).when(spyService).getColumns(DS, "demo", "t1");
        doReturn(List.of()).when(spyService).getIndexes(DS, "demo", "t1");
        doReturn(null).when(spyService).getTableDdl(DS, "demo", "t1");

        TableDetail detail = spyService.getTableDetail(DS, "demo", "t1");
        assertNull(detail.getTableInfo());
    }

    @Test
    void getTableDetailShouldIterateWithoutMatchWhenTableAbsentInList() {
        DbviewMetadataService spyService = org.mockito.Mockito.spy(service);
        TableInfo other = new TableInfo();
        other.setTableName("t_other");
        doReturn(List.of(other)).when(spyService).getTables(DS, "demo");
        doReturn(List.of()).when(spyService).getColumns(DS, "demo", "t1");
        doReturn(List.of()).when(spyService).getIndexes(DS, "demo", "t1");
        doReturn(null).when(spyService).getTableDdl(DS, "demo", "t1");

        TableDetail detail = spyService.getTableDetail(DS, "demo", "t1");
        assertNull(detail.getTableInfo());
    }

    // ===== 缓存刷新 =====

    @Test
    void refreshCacheShouldDeleteKeysWhenPresent() {
        when(redisTemplate.keys("dbview:metadata:ds_x:*")).thenReturn(Set.of("dbview:metadata:ds_x:tables:demo:t1"));
        service.refreshCache(DS);
        verify(redisHelper).delete(Set.of("dbview:metadata:ds_x:tables:demo:t1"));
    }

    @Test
    void refreshCacheShouldSkipWhenKeysNullOrEmpty() {
        when(redisTemplate.keys("dbview:metadata:ds_x:*")).thenReturn(null);
        service.refreshCache(DS);
        when(redisTemplate.keys("dbview:metadata:ds_y:*")).thenReturn(Set.of());
        service.refreshCache("ds_y");
        verify(redisHelper, never()).delete(ArgumentMatchers.<Set<String>>any());
    }
}
