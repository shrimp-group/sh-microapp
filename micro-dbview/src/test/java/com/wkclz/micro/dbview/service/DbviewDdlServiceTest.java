package com.wkclz.micro.dbview.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.core.identity.UserIdentity;
import com.wkclz.micro.dbview.bean.dto.ColumnDefinition;
import com.wkclz.micro.dbview.bean.dto.ColumnInfo;
import com.wkclz.micro.dbview.bean.dto.DdlPreview;
import com.wkclz.micro.dbview.bean.dto.DdlRequest;
import com.wkclz.micro.dbview.bean.dto.IndexDefinition;
import com.wkclz.micro.dbview.bean.entity.DbviewDatasource;
import com.wkclz.micro.dbview.bean.enums.DdlType;
import com.wkclz.micro.dbview.config.DbviewConfig;
import com.wkclz.micro.dbview.mapper.DbviewDatasourceMapper;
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
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * DDL 服务单元测试（mock JDBC 连接 + 假驱动 com.mysql.cj.jdbc.Driver，不连真库）。
 * DDL 经 CompletableFuture 异步线程真实执行，Druid testOnBorrow 校验查询由独立 validateStmt 消化。
 * 覆盖：8 类 DDL 生成与校验、COMMENT_COLUMN 元数据自动补全、预览、执行成功/失败与历史落库、缓存刷新
 */
@ExtendWith(MockitoExtension.class)
class DbviewDdlServiceTest {

    @Mock
    private DbviewDatasourceMapper datasourceMapper;

    @Mock
    private DbviewConnectionService connectionService;

    @Mock
    private DbviewDatasourcePermissionService permissionService;

    @Mock
    private DbviewSqlHistoryService sqlHistoryService;

    @Mock
    private DbviewMetadataService metadataService;

    @Mock
    private DbviewConfig dbviewConfig;

    @InjectMocks
    private DbviewDdlService service;

    @AfterEach
    void tearDown() {
        IdentityContext.clear();
        com.mysql.cj.jdbc.Driver.clear();
    }

    @BeforeEach
    void login() {
        UserIdentity identity = new UserIdentity();
        identity.setUserCode("U1");
        IdentityContext.set(identity, "token");
    }

    private DdlRequest request(DdlType ddlType) {
        DdlRequest request = new DdlRequest();
        request.setDatasourceId(1L);
        request.setSchemaName("demo");
        request.setTableName("t1");
        request.setDdlType(ddlType);
        return request;
    }

    private ColumnDefinition column() {
        ColumnDefinition column = new ColumnDefinition();
        column.setColumnName("age");
        column.setColumnType("int");
        return column;
    }

    private IndexDefinition index() {
        IndexDefinition index = new IndexDefinition();
        index.setIndexName("idx_age");
        index.setColumnNames(List.of("age"));
        return index;
    }

    private void stubDatasourceFound(String username) {
        DbviewDatasource ds = new DbviewDatasource();
        ds.setId(1L);
        ds.setJdbcUrl("jdbc:mockdb://127.0.0.1:3306/db");
        ds.setUsername(username);
        ds.setPassword("enc");
        when(datasourceMapper.selectById(1L)).thenReturn(ds);
        when(connectionService.decryptPassword("enc")).thenReturn("plain");
    }

    /**
     * mock 物理连接：createStatement 第一次返回 Druid 校验 Statement，第二次返回业务 Statement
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

    // ===== preview：8 类 DDL 生成 =====

    @Test
    void previewShouldGenerateAddColumn() {
        ColumnDefinition col = column();
        col.setNullable(Boolean.FALSE);
        col.setDefaultValue("0");
        col.setColumnComment("年龄");
        col.setAfterColumn("id");
        DdlRequest request = request(DdlType.ADD_COLUMN);
        request.setColumn(col);

        DdlPreview preview = service.preview(request);
        assertEquals("ALTER TABLE `demo`.`t1` ADD COLUMN `age` int NOT NULL DEFAULT '0' COMMENT '年龄' AFTER `id`",
            preview.getDdl());
        assertEquals(1L, preview.getDatasourceId());
        assertEquals("demo", preview.getSchemaName());
        assertEquals("t1", preview.getTableName());
    }

    @Test
    void previewShouldGenerateDropAndModifyColumn() {
        DdlRequest drop = request(DdlType.DROP_COLUMN);
        ColumnDefinition col = column();
        drop.setColumn(col);
        assertEquals("ALTER TABLE `demo`.`t1` DROP COLUMN `age`", service.preview(drop).getDdl());

        DdlRequest modify = request(DdlType.MODIFY_COLUMN);
        ColumnDefinition modifyCol = column();
        modifyCol.setColumnComment("年龄注释");
        modify.setColumn(modifyCol);
        assertEquals("ALTER TABLE `demo`.`t1` MODIFY COLUMN `age` int COMMENT '年龄注释'",
            service.preview(modify).getDdl());
    }

    @Test
    void previewShouldGenerateAddAndDropIndex() {
        DdlRequest add = request(DdlType.ADD_INDEX);
        IndexDefinition idx = index();
        idx.setUnique(Boolean.TRUE);
        idx.setComment("年龄索引");
        idx.setColumnNames(List.of("age", "name"));
        add.setIndex(idx);
        assertEquals("ALTER TABLE `demo`.`t1` ADD UNIQUE INDEX `idx_age` (`age`, `name`) COMMENT '年龄索引'",
            service.preview(add).getDdl());

        DdlRequest drop = request(DdlType.DROP_INDEX);
        drop.setIndex(index());
        assertEquals("ALTER TABLE `demo`.`t1` DROP INDEX `idx_age`", service.preview(drop).getDdl());
    }

    @Test
    void previewShouldGenerateRenameAndCommentTable() {
        DdlRequest rename = request(DdlType.RENAME_TABLE);
        rename.setNewTableName("t2");
        assertEquals("RENAME TABLE `demo`.`t1` TO `demo`.`t2`", service.preview(rename).getDdl());

        DdlRequest comment = request(DdlType.COMMENT_TABLE);
        comment.setTableComment("用户表");
        assertEquals("ALTER TABLE `demo`.`t1` COMMENT '用户表'", service.preview(comment).getDdl());
    }

    @Test
    void previewShouldGenerateCommentColumnWithFullDefinition() {
        DdlRequest comment = request(DdlType.COMMENT_COLUMN);
        ColumnDefinition col = column();
        col.setColumnType(null);
        col.setNullable(null);
        col.setColumnComment("年龄");
        comment.setColumn(col);

        ColumnInfo current = new ColumnInfo();
        current.setColumnName("age");
        current.setColumnType("int unsigned");
        current.setNullable(Boolean.FALSE);
        when(metadataService.getColumns(1L, "demo", "t1")).thenReturn(List.of(current));

        assertEquals("ALTER TABLE `demo`.`t1` MODIFY COLUMN `age` int unsigned NOT NULL COMMENT '年龄'",
            service.preview(comment).getDdl());
    }

    @Test
    void previewShouldGenerateCommentColumnWithoutLookupWhenTypeGiven() {
        DdlRequest comment = request(DdlType.COMMENT_COLUMN);
        ColumnDefinition col = column();
        col.setColumnComment("年'龄");
        comment.setColumn(col);

        assertEquals("ALTER TABLE `demo`.`t1` MODIFY COLUMN `age` int COMMENT '年\\'龄'",
            service.preview(comment).getDdl());
    }

    @Test
    void previewShouldUseUnqualifiedTableWhenSchemaBlank() {
        DdlRequest request = request(DdlType.DROP_COLUMN);
        request.setSchemaName(" ");
        request.setColumn(column());
        assertEquals("ALTER TABLE `t1` DROP COLUMN `age`", service.preview(request).getDdl());
    }

    // ===== preview：校验分支 =====

    @Test
    void previewShouldRejectInvalidAddColumn() {
        DdlRequest request = request(DdlType.ADD_COLUMN);
        request.setColumn(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("字段定义不能为空", ex.getMessage());

        request.setColumn(new ColumnDefinition());
        assertEquals("字段定义不能为空", assertThrows(ValidationException.class, () -> service.preview(request)).getMessage());
    }

    @Test
    void previewShouldRejectInvalidDropColumn() {
        DdlRequest request = request(DdlType.DROP_COLUMN);
        request.setColumn(new ColumnDefinition());
        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("字段名不能为空", ex.getMessage());
    }

    @Test
    void previewShouldRejectModifyColumnWithoutType() {
        DdlRequest request = request(DdlType.MODIFY_COLUMN);
        ColumnDefinition col = column();
        col.setColumnType(" ");
        request.setColumn(col);
        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("修改字段时必须指定字段类型", ex.getMessage());
    }

    @Test
    void previewShouldRejectModifyColumnWhenColumnAbsent() {
        DdlRequest request = request(DdlType.MODIFY_COLUMN);
        request.setColumn(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("字段定义不能为空", ex.getMessage());
    }

    @Test
    void previewShouldGenerateModifyColumnWithFullAttributes() {
        DdlRequest request = request(DdlType.MODIFY_COLUMN);
        ColumnDefinition col = column();
        col.setNullable(Boolean.FALSE);
        col.setDefaultValue("0");
        col.setColumnComment("年龄");
        col.setAfterColumn("id");
        request.setColumn(col);
        assertEquals("ALTER TABLE `demo`.`t1` MODIFY COLUMN `age` int NOT NULL DEFAULT '0' COMMENT '年龄' AFTER `id`",
            service.preview(request).getDdl());
    }

    @Test
    void previewShouldRejectInvalidAddIndex() {
        DdlRequest request = request(DdlType.ADD_INDEX);
        request.setIndex(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("索引定义不能为空", ex.getMessage());

        IndexDefinition idx = new IndexDefinition();
        idx.setIndexName("idx");
        request.setIndex(idx);
        assertEquals("索引字段不能为空", assertThrows(ValidationException.class, () -> service.preview(request)).getMessage());
    }

    @Test
    void previewShouldRejectInvalidDropIndex() {
        DdlRequest request = request(DdlType.DROP_INDEX);
        request.setIndex(new IndexDefinition());
        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("索引名不能为空", ex.getMessage());
    }

    @Test
    void previewShouldRejectBlankNewTableName() {
        DdlRequest request = request(DdlType.RENAME_TABLE);
        request.setNewTableName(" ");
        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("新表名不能为空", ex.getMessage());
    }

    @Test
    void previewShouldRejectBlankTableComment() {
        DdlRequest request = request(DdlType.COMMENT_TABLE);
        request.setTableComment("");
        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("表注释不能为空", ex.getMessage());
    }

    @Test
    void previewShouldRejectInvalidCommentColumn() {
        DdlRequest request = request(DdlType.COMMENT_COLUMN);
        request.setColumn(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("字段名不能为空", ex.getMessage());

        ColumnDefinition col = column();
        col.setColumnComment(" ");
        request.setColumn(col);
        assertEquals("字段注释不能为空",
            assertThrows(ValidationException.class, () -> service.preview(request)).getMessage());
    }

    @Test
    void previewShouldRejectCommentColumnWhenLookupMissed() {
        DdlRequest request = request(DdlType.COMMENT_COLUMN);
        ColumnDefinition col = column();
        col.setColumnType(null);
        col.setNullable(null);
        col.setColumnComment("年龄");
        request.setColumn(col);
        when(metadataService.getColumns(1L, "demo", "t1")).thenReturn(List.of());

        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("无法获取字段 age 的当前类型，请手动指定 columnType", ex.getMessage());
    }

    @Test
    void previewShouldRejectCommentColumnWhenLookupHasNoMatch() {
        DdlRequest request = request(DdlType.COMMENT_COLUMN);
        ColumnDefinition col = column();
        col.setColumnType(null);
        col.setNullable(null);
        col.setColumnComment("年龄");
        request.setColumn(col);
        ColumnInfo other = new ColumnInfo();
        other.setColumnName("name");
        other.setColumnType("varchar(64)");
        when(metadataService.getColumns(1L, "demo", "t1")).thenReturn(List.of(other));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("无法获取字段 age 的当前类型，请手动指定 columnType", ex.getMessage());
    }

    @Test
    void previewShouldRejectCommentColumnWhenLookupThrows() {
        DdlRequest request = request(DdlType.COMMENT_COLUMN);
        ColumnDefinition col = column();
        col.setColumnType(null);
        col.setNullable(null);
        col.setColumnComment("年龄");
        request.setColumn(col);
        when(metadataService.getColumns(1L, "demo", "t1")).thenThrow(new IllegalStateException("cache broken"));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.preview(request));
        assertEquals("无法获取字段 age 的当前类型，请手动指定 columnType", ex.getMessage());
    }

    @Test
    void previewShouldFillTypeFromLookupWhenOnlyNullableMissing() {
        DdlRequest request = request(DdlType.COMMENT_COLUMN);
        ColumnDefinition col = column();
        col.setColumnType("varchar(64)");
        col.setNullable(null);
        col.setColumnComment("姓名");
        request.setColumn(col);

        ColumnInfo current = new ColumnInfo();
        current.setColumnName("age");
        current.setColumnType("varchar(999)");
        current.setNullable(Boolean.TRUE);
        when(metadataService.getColumns(1L, "demo", "t1")).thenReturn(List.of(current));

        assertEquals("ALTER TABLE `demo`.`t1` MODIFY COLUMN `age` varchar(64) COMMENT '姓名'",
            service.preview(request).getDdl());
    }

    // ===== execute：表单驱动执行 =====

    @Test
    void executeShouldRunDdlAndRefreshCache() throws SQLException {
        stubDatasourceFound("ddl-execute");
        Statement stmt = mock(Statement.class);
        com.mysql.cj.jdbc.Driver.provide(jdbcConnection(stmt));

        DdlRequest request = request(DdlType.ADD_COLUMN);
        request.setColumn(column());

        service.execute(request);
        verify(permissionService).check(eq(1L), eq("ALTER TABLE"), eq(Boolean.TRUE));
        verify(stmt).execute("ALTER TABLE `demo`.`t1` ADD COLUMN `age` int");
        verify(sqlHistoryService).insertHistory(eq(1L), eq("U1"), any(), eq("ALTER"), eq(1), eq(0L), any(), isNull());
        verify(metadataService).refreshCache(1L);
    }

    @Test
    void executeShouldRecordFailureAndThrow() throws SQLException {
        stubDatasourceFound("ddl-fail");
        Statement stmt = mock(Statement.class);
        doThrow(new SQLException("ddl broken")).when(stmt).execute(any());
        com.mysql.cj.jdbc.Driver.provide(jdbcConnection(stmt));

        DdlRequest request = request(DdlType.ADD_COLUMN);
        request.setColumn(column());

        ValidationException ex = assertThrows(ValidationException.class, () -> service.execute(request));
        assertTrue(ex.getMessage().startsWith("DDL执行失败: "));
        ArgumentCaptor<String> errorCaptor = ArgumentCaptor.forClass(String.class);
        verify(sqlHistoryService).insertHistory(eq(1L), eq("U1"), any(), eq("ALTER"), eq(0), eq(0L), any(), errorCaptor.capture());
        assertEquals("ddl broken", errorCaptor.getValue());
        verify(metadataService, never()).refreshCache(1L);
    }

    @Test
    void executeShouldRejectWhenDatasourceAbsent() {
        when(datasourceMapper.selectById(1L)).thenReturn(null);
        DdlRequest request = request(DdlType.ADD_COLUMN);
        request.setColumn(column());
        ValidationException ex = assertThrows(ValidationException.class, () -> service.execute(request));
        assertEquals("数据源不存在: 1", ex.getMessage());
    }

    // ===== executeDdl：预览确认后执行 DDL 字符串 =====

    @Test
    void executeDdlShouldCheckPermissionAndRun() throws SQLException {
        stubDatasourceFound("ddl-string");
        Statement stmt = mock(Statement.class);
        com.mysql.cj.jdbc.Driver.provide(jdbcConnection(stmt));

        service.executeDdl(1L, "demo", "ALTER TABLE `demo`.`t1` ADD COLUMN `a` int", Boolean.TRUE);
        verify(permissionService).check(eq(1L), anyString(), eq(Boolean.TRUE));
        verify(stmt).execute("ALTER TABLE `demo`.`t1` ADD COLUMN `a` int");
        verify(metadataService).refreshCache(1L);
    }
}
