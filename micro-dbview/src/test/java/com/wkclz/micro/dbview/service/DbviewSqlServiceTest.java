package com.wkclz.micro.dbview.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.core.identity.UserIdentity;
import com.wkclz.micro.dbview.bean.dto.SqlExecuteRequest;
import com.wkclz.micro.dbview.bean.dto.SqlResult;
import com.wkclz.micro.dbview.bean.entity.DbviewSqlHistory;
import com.wkclz.micro.dbview.config.DbviewConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 动态 SQL 执行服务单元测试（mock ConnectionService + JDBC 连接，不连真库）。
 * 连接层经 mock DbviewConnectionService.execute 拦截回调并应用到 mock 连接，模拟 DsApi 路由后执行。
 * 覆盖：空 SQL/多语句拒绝、SELECT/SHOW/UPDATE/ALTER/OTHER 五类执行路径、截断、执行历史成败落库
 */
@ExtendWith(MockitoExtension.class)
class DbviewSqlServiceTest {

    private static final String DS = "ds_x";

    @Mock
    private DbviewConnectionService connectionService;

    @Mock
    private DbviewDatasourcePermissionService permissionService;

    @Mock
    private DbviewSqlHistoryService sqlHistoryService;

    @Mock
    private DbviewConfig dbviewConfig;

    @InjectMocks
    private DbviewSqlService service;

    @AfterEach
    void tearDown() {
        IdentityContext.clear();
    }

    @BeforeEach
    void login() {
        UserIdentity identity = new UserIdentity();
        identity.setUserCode("U1");
        IdentityContext.set(identity, "token");
    }

    private SqlExecuteRequest request(String sql, Integer maxRows, Boolean confirmDangerous) {
        SqlExecuteRequest request = new SqlExecuteRequest();
        request.setDsCode(DS);
        request.setSql(sql);
        request.setMaxRows(maxRows);
        request.setConfirmDangerous(confirmDangerous);
        return request;
    }

    private void stubConfig() {
        when(dbviewConfig.getMaxRows()).thenReturn(1000);
        when(dbviewConfig.getMaxRowsLimit()).thenReturn(10000);
    }

    /**
     * 拦截 execute 回调并应用到 mock 连接，模拟路由作用域内的 JDBC 执行
     */
    private void stubExecute(Connection conn) {
        when(connectionService.execute(eq(DS), any())).thenAnswer(inv -> {
            DbviewConnectionService.ThrowingFunction<Connection, Object> action = inv.getArgument(1);
            return action.apply(conn);
        });
    }

    /**
     * 构造带单列元数据与指定行数的 ResultSet
     */
    private ResultSet singleColumnResultSet(String label, Object... values) throws SQLException {
        ResultSet rs = mock(ResultSet.class);
        ResultSetMetaData meta = mock(ResultSetMetaData.class);
        when(rs.getMetaData()).thenReturn(meta);
        when(meta.getColumnCount()).thenReturn(1);
        when(meta.getColumnLabel(1)).thenReturn(label);
        Boolean[] nextReturns = new Boolean[values.length + 1];
        for (int i = 0; i < values.length + 1; i++) {
            nextReturns[i] = i < values.length;
        }
        when(rs.next()).thenReturn(nextReturns[0], java.util.Arrays.copyOfRange(nextReturns, 1, nextReturns.length));
        if (values.length > 0) {
            Object[] valueArray = values;
            when(rs.getObject(1)).thenReturn(valueArray[0],
                java.util.Arrays.copyOfRange(valueArray, 1, valueArray.length));
        }
        return rs;
    }

    // ===== 入参校验 =====

    @Test
    void executeShouldRejectBlankSql() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.execute(request("   ", null, false)));
        assertEquals("SQL不能为空", ex.getMessage());
        verifyNoInteractions(permissionService);
    }

    @Test
    void executeShouldRejectMultipleStatements() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.execute(request("select 1; delete from t", null, false)));
        assertEquals("一次只能执行一条SQL语句", ex.getMessage());
    }

    @Test
    void executeShouldAllowSemicolonInsideQuote() throws SQLException {
        stubConfig();
        Statement stmt = mock(Statement.class);
        ResultSet quotedRs = singleColumnResultSet("';'");
        when(stmt.executeQuery(anyString())).thenReturn(quotedRs);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        SqlResult result = service.execute(request("select ';'", null, false));
        assertEquals("SELECT", result.getSqlType());
        assertTrue(result.getRows().isEmpty());
    }

    @Test
    void executeShouldAllowSemicolonInsideDoubleQuote() throws SQLException {
        stubConfig();
        Statement stmt = mock(Statement.class);
        ResultSet dqRs = singleColumnResultSet("v");
        when(stmt.executeQuery(anyString())).thenReturn(dqRs);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        SqlResult result = service.execute(request("select \"a;b\"", null, false));
        assertEquals("SELECT", result.getSqlType());
        assertTrue(result.getRows().isEmpty());
    }

    @Test
    void executeShouldStripTrailingSemicolonAsSingleStatement() throws SQLException {
        stubConfig();
        Statement stmt = mock(Statement.class);
        ResultSet tailRs = singleColumnResultSet("v");
        when(stmt.executeQuery(anyString())).thenReturn(tailRs);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        SqlResult result = service.execute(request("select 1;", null, false));
        assertEquals("SELECT", result.getSqlType());
        assertTrue(result.getRows().isEmpty());
    }

    // ===== SELECT/SHOW 读路径 =====

    @Test
    void executeShouldReadRowsAndTruncate() throws SQLException {
        // maxRows 由请求显式指定，仅消费 getMaxRowsLimit 桩
        when(dbviewConfig.getMaxRowsLimit()).thenReturn(10000);

        Statement stmt = mock(Statement.class);
        ResultSet rs = mock(ResultSet.class);
        ResultSetMetaData meta = mock(ResultSetMetaData.class);
        when(stmt.executeQuery(anyString())).thenReturn(rs);
        when(rs.getMetaData()).thenReturn(meta);
        when(meta.getColumnCount()).thenReturn(2);
        when(meta.getColumnLabel(1)).thenReturn("id");
        when(meta.getColumnLabel(2)).thenReturn("name");
        when(rs.next()).thenReturn(true, true, true, true, false);
        when(rs.getObject(1)).thenReturn(1L, 2L);
        when(rs.getObject(2)).thenReturn("a", "b");
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        SqlResult result = service.execute(request("select * from t limit 5", 2, false));
        assertEquals(List.of("id", "name"), result.getColumns());
        assertEquals(2, result.getRows().size());
        assertEquals(Map.of("id", 1L, "name", "a"), result.getRows().get(0));
        assertEquals(2L, result.getTotal());
        assertEquals(0L, result.getAffectedRows());
        assertTrue(result.getTruncated());
        assertEquals("SELECT", result.getSqlType());
        verify(permissionService).check(DS, "select * from t limit 5", false);
        verify(sqlHistoryService).insertHistory(eq(DS), eq("U1"), eq("select * from t limit 5"),
            eq("SELECT"), eq(1), eq(0L), any(), isNull());
    }

    @Test
    void executeShouldReadWithoutTruncation() throws SQLException {
        stubConfig();

        Statement stmt = mock(Statement.class);
        ResultSet showRs = singleColumnResultSet("id", 9L);
        when(stmt.executeQuery(anyString())).thenReturn(showRs);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        SqlResult result = service.execute(request("show tables", null, false));
        assertEquals(1, result.getRows().size());
        assertEquals(1L, result.getTotal());
        assertFalse(Boolean.TRUE.equals(result.getTruncated()));
        assertEquals("SHOW", result.getSqlType());
    }

    // ===== 写路径 =====

    @Test
    void executeShouldHandleUpdateWithAffectedRows() throws SQLException {
        stubConfig();

        Statement stmt = mock(Statement.class);
        when(stmt.executeUpdate(anyString())).thenReturn(7);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        SqlResult result = service.execute(request("update t set a=1 where id=1", null, true));
        assertTrue(result.getColumns().isEmpty());
        assertEquals(0L, result.getTotal());
        assertEquals(7L, result.getAffectedRows());
        assertEquals("UPDATE", result.getSqlType());
        verify(sqlHistoryService).insertHistory(eq(DS), eq("U1"), anyString(), eq("UPDATE"),
            eq(1), eq(7L), any(), isNull());
    }

    // ===== DDL 路径 =====

    @Test
    void executeShouldHandleDdlStatement() throws SQLException {
        stubConfig();

        Statement stmt = mock(Statement.class);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        SqlResult result = service.execute(request("alter table t add column a int", null, true));
        assertEquals("ALTER", result.getSqlType());
        assertEquals(0L, result.getAffectedRows());
        assertTrue(result.getRows().isEmpty());
    }

    // ===== OTHER 路径 =====

    @Test
    void executeShouldHandleOtherWithResultSet() throws SQLException {
        stubConfig();

        Statement stmt = mock(Statement.class);
        ResultSet rs = mock(ResultSet.class);
        ResultSetMetaData meta = mock(ResultSetMetaData.class);
        when(stmt.execute(anyString())).thenReturn(true);
        when(stmt.getResultSet()).thenReturn(rs);
        when(rs.getMetaData()).thenReturn(meta);
        when(meta.getColumnCount()).thenReturn(1);
        when(meta.getColumnLabel(1)).thenReturn("v");
        when(rs.next()).thenReturn(true, false);
        when(rs.getObject(1)).thenReturn(5);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        SqlResult result = service.execute(request("values (1)", null, false));
        assertEquals(List.of("v"), result.getColumns());
        assertEquals(1L, result.getTotal());
        assertNull(result.getAffectedRows());
        assertEquals("OTHER", result.getSqlType());
    }

    @Test
    void executeShouldHandleOtherWithoutResultSet() throws SQLException {
        stubConfig();

        Statement stmt = mock(Statement.class);
        when(stmt.execute(anyString())).thenReturn(false);
        when(stmt.getUpdateCount()).thenReturn(3);
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        SqlResult result = service.execute(request("set @x = 1", null, false));
        assertTrue(result.getRows().isEmpty());
        assertEquals(0L, result.getTotal());
        assertEquals(3L, result.getAffectedRows());
    }

    // ===== 失败路径 =====

    @Test
    void executeShouldRecordFailureHistoryAndThrow() throws SQLException {
        stubConfig();

        Statement stmt = mock(Statement.class);
        when(stmt.executeQuery(anyString())).thenThrow(new SQLException("syntax error"));
        Connection conn = mock(Connection.class);
        when(conn.createStatement()).thenReturn(stmt);
        stubExecute(conn);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.execute(request("select 1", null, false)));
        assertTrue(ex.getMessage().startsWith("SQL执行失败: "));
        ArgumentCaptor<String> errorCaptor = ArgumentCaptor.forClass(String.class);
        verify(sqlHistoryService).insertHistory(eq(DS), eq("U1"), eq("select 1"),
            eq("SELECT"), eq(0), eq(0L), any(), errorCaptor.capture());
        assertEquals("syntax error", errorCaptor.getValue());
    }

    // ===== 历史分页 =====

    @Test
    void getHistoryPageShouldDelegate() {
        PageData<DbviewSqlHistory> pageData = PageData.empty();
        DbviewSqlHistory query = new DbviewSqlHistory();
        when(sqlHistoryService.getHistoryPage(query)).thenReturn(pageData);
        assertEquals(pageData, service.getHistoryPage(query));
    }
}
