package com.wkclz.micro.dbview.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.dbview.bean.dto.ColumnInfo;
import com.wkclz.micro.dbview.bean.dto.IndexInfo;
import com.wkclz.micro.dbview.bean.dto.TableDetail;
import com.wkclz.micro.dbview.bean.dto.TableInfo;
import com.wkclz.micro.dbview.bean.entity.DbviewDatasource;
import com.wkclz.micro.dbview.config.DbviewConfig;
import com.wkclz.micro.dbview.mapper.DbviewDatasourceMapper;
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
 * 元数据服务单元测试（mock JDBC Connection/Statement/ResultSet，不连真库）。
 * <p>
 * 连接经 DataSourceInfo.getConnect + Druid 真实池化获取，异步线程自然执行：
 * 测试以假驱动（com.mysql.cj.jdbc.Driver 测试桩，类路径优先于真实驱动）返回 mock 连接，
 * 每个 case 使用独立的 jdbcUrl 避免连接池缓存串扰；Druid testOnBorrow 校验查询
 * （createStatement → executeQuery → next）由独立的 validateStmt 消化，不污染业务 stub。
 * <p>
 * 覆盖：schemas/tables/columns/indexes/ddl 查询与缓存、表详情聚合、缓存刷新、数据源缺失与 SQL 异常分支
 */
@ExtendWith(MockitoExtension.class)
class DbviewMetadataServiceTest {

    @Mock
    private DbviewDatasourceMapper datasourceMapper;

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
        ReflectionTestUtils.setField(service, "datasourceMapper", datasourceMapper);
        ReflectionTestUtils.setField(service, "connectionService", connectionService);
        ReflectionTestUtils.setField(service, "dbviewConfig", dbviewConfig);
        ReflectionTestUtils.setField(service, "redisHelper", redisHelper);
        ReflectionTestUtils.setField(service, "redisTemplate", redisTemplate);
    }

    /**
     * 构造 mock 物理连接：createStatement 第一次返回 Druid 校验专用 Statement，第二次返回业务 Statement
     */
    private Connection jdbcConnection(Statement serviceStmt) throws SQLException {
        Connection conn = mock(Connection.class);
        Statement validateStmt = mock(Statement.class);
        ResultSet validateRs = mock(ResultSet.class);
        when(conn.createStatement()).thenReturn(validateStmt, serviceStmt);
        when(validateStmt.executeQuery(anyString())).thenReturn(validateRs);
        when(validateRs.next()).thenReturn(true);
        return conn;
    }

    private Connection connectionReturningPreparedResultSet(ResultSet rs) throws SQLException {
        Connection conn = mock(Connection.class);
        PreparedStatement ps = mock(PreparedStatement.class);
        when(conn.prepareStatement(anyString())).thenReturn(ps);
        when(ps.executeQuery()).thenReturn(rs);
        Statement validateStmt = mock(Statement.class);
        ResultSet validateRs = mock(ResultSet.class);
        when(conn.createStatement()).thenReturn(validateStmt);
        when(validateStmt.executeQuery(anyString())).thenReturn(validateRs);
        when(validateRs.next()).thenReturn(true);
        return conn;
    }

    private ResultSet resultSetOf(int rows) throws SQLException {
        ResultSet rs = mock(ResultSet.class);
        when(rs.next()).thenReturn(rows >= 1, rows >= 2, false);
        return rs;
    }

    private void stubDatasource(Long datasourceId, String username) {
        DbviewDatasource ds = new DbviewDatasource();
        ds.setId(datasourceId);
        ds.setJdbcUrl("jdbc:mockdb://127.0.0.1:3306/db");
        ds.setUsername(username);
        ds.setPassword("enc");
        when(datasourceMapper.selectById(datasourceId)).thenReturn(ds);
        when(connectionService.decryptPassword("enc")).thenReturn("plain");
    }

    // ===== schemas =====

    @Test
    void getSchemasShouldReturnCachedList() {
        when(redisHelper.get("dbview:metadata:1:schemas")).thenReturn(List.of("cached_db"));
        assertEquals(List.of("cached_db"), service.getSchemas(1L));
        verify(datasourceMapper, never()).selectById(1L);
    }

    @Test
    void getSchemasShouldQueryAndCache() throws SQLException {
        stubDatasource(1L, "meta-schemas");
        when(dbviewConfig.getMetadataCacheTtl()).thenReturn(300);
        when(redisHelper.get("dbview:metadata:1:schemas")).thenReturn(null);

        ResultSet rs = resultSetOf(2);
        when(rs.getString(1)).thenReturn("db1", "db2");
        Statement stmt = mock(Statement.class);
        when(stmt.executeQuery(anyString())).thenReturn(rs);
        Connection conn = jdbcConnection(stmt);

        com.mysql.cj.jdbc.Driver.provide(conn);
        try {
            assertEquals(List.of("db1", "db2"), service.getSchemas(1L));
        } finally {
            com.mysql.cj.jdbc.Driver.clear();
        }
        verify(redisHelper).set(eq("dbview:metadata:1:schemas"), eq(List.of("db1", "db2")), eq(300L), any());
    }

    @Test
    void getSchemasShouldRejectWhenDatasourceAbsent() {
        when(redisHelper.get(anyString())).thenReturn(null);
        when(datasourceMapper.selectById(404L)).thenReturn(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> service.getSchemas(404L));
        assertEquals("数据源不存在: 404", ex.getMessage());
    }

    @Test
    void getSchemasShouldWrapSQLException() throws SQLException {
        stubDatasource(10L, "meta-error");
        when(redisHelper.get(anyString())).thenReturn(null);

        Statement stmt = mock(Statement.class);
        when(stmt.executeQuery(anyString())).thenThrow(new SQLException("conn broken"));
        Connection conn = jdbcConnection(stmt);

        com.mysql.cj.jdbc.Driver.provide(conn);
        try {
            assertThrows(Exception.class, () -> service.getSchemas(10L));
        } finally {
            com.mysql.cj.jdbc.Driver.clear();
        }
    }

    @Test
    void getTablesShouldReturnCachedList() {
        when(redisHelper.get("dbview:metadata:2:tables:demo")).thenReturn(List.of(new TableInfo()));
        assertEquals(1, service.getTables(2L, "demo").size());
        verify(datasourceMapper, never()).selectById(2L);
    }

    @Test
    void getTablesShouldQueryInformationSchema() throws SQLException {
        stubDatasource(2L, "meta-tables");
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

        com.mysql.cj.jdbc.Driver.provide(conn);
        try {
            List<TableInfo> tables = service.getTables(2L, "demo");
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
        } finally {
            com.mysql.cj.jdbc.Driver.clear();
        }
        verify(redisHelper).set(eq("dbview:metadata:2:tables:demo"), any(), eq(300L), any());
    }

    @Test
    void getTablesShouldFallbackToCatalogWhenSchemaBlank() throws SQLException {
        stubDatasource(21L, "meta-catalog");
        when(dbviewConfig.getMetadataCacheTtl()).thenReturn(300);
        when(redisHelper.get(anyString())).thenReturn(null);

        ResultSet rs = resultSetOf(0);
        Connection conn = connectionReturningPreparedResultSet(rs);
        when(conn.getCatalog()).thenReturn("fallback");

        com.mysql.cj.jdbc.Driver.provide(conn);
        try {
            assertTrue(service.getTables(21L, null).isEmpty());
        } finally {
            com.mysql.cj.jdbc.Driver.clear();
        }
        verify(conn, org.mockito.Mockito.atLeastOnce()).getCatalog();
    }

    // ===== columns =====

    @Test
    void getColumnsShouldMapMetadataFields() throws SQLException {
        stubDatasource(3L, "meta-columns");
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

        com.mysql.cj.jdbc.Driver.provide(conn);
        try {
            List<ColumnInfo> columns = service.getColumns(3L, "demo", "t1");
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
        } finally {
            com.mysql.cj.jdbc.Driver.clear();
        }
    }

    @Test
    void getColumnsShouldReturnCachedList() {
        when(redisHelper.get("dbview:metadata:3:columns:demo:t1")).thenReturn(List.of(new ColumnInfo()));
        assertEquals(1, service.getColumns(3L, "demo", "t1").size());
        verify(datasourceMapper, never()).selectById(3L);
    }

    // ===== indexes =====

    @Test
    void getIndexesShouldMapShowIndexResult() throws SQLException {
        stubDatasource(4L, "meta-indexes");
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
        Connection conn = jdbcConnection(stmt);

        com.mysql.cj.jdbc.Driver.provide(conn);
        try {
            List<IndexInfo> indexes = service.getIndexes(4L, "demo", "t1");
            assertEquals(2, indexes.size());
            assertEquals("PRIMARY", indexes.get(0).getIndexName());
            assertEquals(Boolean.FALSE, indexes.get(0).getNonUnique());
            assertEquals("id", indexes.get(0).getColumnName());
            assertEquals("BTREE", indexes.get(0).getIndexType());
            assertEquals(1, indexes.get(0).getSeqInIndex());
            assertEquals("idx_code", indexes.get(1).getIndexName());
            assertEquals(Boolean.TRUE, indexes.get(1).getNonUnique());
            assertEquals("备注", indexes.get(1).getComment());
        } finally {
            com.mysql.cj.jdbc.Driver.clear();
        }
    }

    @Test
    void getIndexesShouldReturnCachedList() {
        when(redisHelper.get("dbview:metadata:4:indexes:demo:t1")).thenReturn(List.of(new IndexInfo()));
        assertEquals(1, service.getIndexes(4L, "demo", "t1").size());
        verify(datasourceMapper, never()).selectById(4L);
    }

    // ===== ddl =====

    @Test
    void getTableDdlShouldReturnCachedDdl() {
        when(redisHelper.get("dbview:metadata:5:ddl:demo:t1")).thenReturn("CREATE TABLE t1");
        assertEquals("CREATE TABLE t1", service.getTableDdl(5L, "demo", "t1"));
        verify(datasourceMapper, never()).selectById(5L);
    }

    @Test
    void getTableDdlShouldQueryAndCacheWhenFound() throws SQLException {
        stubDatasource(5L, "meta-ddl");
        when(dbviewConfig.getMetadataCacheTtl()).thenReturn(300);
        when(redisHelper.get(anyString())).thenReturn(null);

        ResultSet rs = mock(ResultSet.class);
        when(rs.next()).thenReturn(true);
        when(rs.getString(2)).thenReturn("CREATE TABLE `t1` (`id` bigint NOT NULL)");
        Statement stmt = mock(Statement.class);
        when(stmt.executeQuery(anyString())).thenReturn(rs);
        Connection conn = jdbcConnection(stmt);

        com.mysql.cj.jdbc.Driver.provide(conn);
        try {
            String ddl = service.getTableDdl(5L, "demo", "t1");
            assertTrue(ddl.startsWith("CREATE TABLE"));
            verify(redisHelper).set(eq("dbview:metadata:5:ddl:demo:t1"), eq(ddl), eq(300L), any());
        } finally {
            com.mysql.cj.jdbc.Driver.clear();
        }
    }

    @Test
    void getTableDdlShouldReturnNullWhenRowAbsent() throws SQLException {
        stubDatasource(5L, "meta-ddl-empty");
        when(redisHelper.get(anyString())).thenReturn(null);

        ResultSet rs = mock(ResultSet.class);
        when(rs.next()).thenReturn(false);
        Statement stmt = mock(Statement.class);
        when(stmt.executeQuery(anyString())).thenReturn(rs);
        Connection conn = jdbcConnection(stmt);

        com.mysql.cj.jdbc.Driver.provide(conn);
        try {
            assertNull(service.getTableDdl(5L, "demo", "t1"));
        } finally {
            com.mysql.cj.jdbc.Driver.clear();
        }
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
        doReturn(List.of(tableInfo)).when(spyService).getTables(6L, "demo");
        doReturn(List.of(column)).when(spyService).getColumns(6L, "demo", "t1");
        doReturn(List.of(index)).when(spyService).getIndexes(6L, "demo", "t1");
        doReturn("CREATE TABLE t1").when(spyService).getTableDdl(6L, "demo", "t1");

        TableDetail detail = spyService.getTableDetail(6L, "demo", "t1");
        assertNotNull(detail.getTableInfo());
        assertEquals("t1", detail.getTableInfo().getTableName());
        assertEquals(1, detail.getColumns().size());
        assertEquals(1, detail.getIndexes().size());
        assertEquals("CREATE TABLE t1", detail.getDdl());
    }

    @Test
    void getTableDetailShouldKeepNullWhenTableNotMatched() {
        DbviewMetadataService spyService = org.mockito.Mockito.spy(service);
        doReturn(List.of()).when(spyService).getTables(6L, "demo");
        doReturn(List.of()).when(spyService).getColumns(6L, "demo", "t1");
        doReturn(List.of()).when(spyService).getIndexes(6L, "demo", "t1");
        doReturn(null).when(spyService).getTableDdl(6L, "demo", "t1");

        TableDetail detail = spyService.getTableDetail(6L, "demo", "t1");
        assertNull(detail.getTableInfo());
    }

    @Test
    void getTableDetailShouldIterateWithoutMatchWhenTableAbsentInList() {
        DbviewMetadataService spyService = org.mockito.Mockito.spy(service);
        TableInfo other = new TableInfo();
        other.setTableName("t_other");
        doReturn(List.of(other)).when(spyService).getTables(6L, "demo");
        doReturn(List.of()).when(spyService).getColumns(6L, "demo", "t1");
        doReturn(List.of()).when(spyService).getIndexes(6L, "demo", "t1");
        doReturn(null).when(spyService).getTableDdl(6L, "demo", "t1");

        TableDetail detail = spyService.getTableDetail(6L, "demo", "t1");
        assertNull(detail.getTableInfo());
    }

    // ===== 缓存刷新 =====

    @Test
    void refreshCacheShouldDeleteKeysWhenPresent() {
        when(redisTemplate.keys("dbview:metadata:7:*")).thenReturn(Set.of("dbview:metadata:7:tables:demo:t1"));
        service.refreshCache(7L);
        verify(redisHelper).delete(Set.of("dbview:metadata:7:tables:demo:t1"));
    }

    @Test
    void refreshCacheShouldSkipWhenKeysNullOrEmpty() {
        when(redisTemplate.keys("dbview:metadata:8:*")).thenReturn(null);
        service.refreshCache(8L);
        when(redisTemplate.keys("dbview:metadata:9:*")).thenReturn(Set.of());
        service.refreshCache(9L);
        verify(redisHelper, never()).delete(ArgumentMatchers.<Set<String>>any());
    }
}
