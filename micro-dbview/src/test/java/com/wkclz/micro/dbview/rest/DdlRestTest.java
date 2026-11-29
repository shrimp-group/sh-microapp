package com.wkclz.micro.dbview.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.dbview.bean.dto.DdlExecuteRequest;
import com.wkclz.micro.dbview.bean.dto.DdlPreview;
import com.wkclz.micro.dbview.bean.dto.DdlRequest;
import com.wkclz.micro.dbview.bean.enums.DdlType;
import com.wkclz.micro.dbview.service.DbviewDdlService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.stubbing.Answer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;

/**
 * DDL REST 单元测试：路由强制设置 ddlType 并转发执行
 */
@ExtendWith(MockitoExtension.class)
class DdlRestTest {

    @Mock
    private DbviewDdlService ddlService;

    @InjectMocks
    private DdlRest rest;

    private DdlRequest request() {
        DdlRequest request = new DdlRequest();
        request.setDatasourceId(1L);
        request.setTableName("t1");
        return request;
    }

    private void assertExecutedWith(DdlType expected) {
        verify(ddlService).execute(argThat(req -> expected.equals(req.getDdlType())));
    }

    @Test
    void addColumnShouldForceDdlType() {
        rest.addColumn(request());
        assertExecutedWith(DdlType.ADD_COLUMN);
    }

    @Test
    void dropColumnShouldForceDdlType() {
        rest.dropColumn(request());
        assertExecutedWith(DdlType.DROP_COLUMN);
    }

    @Test
    void modifyColumnShouldForceDdlType() {
        rest.modifyColumn(request());
        assertExecutedWith(DdlType.MODIFY_COLUMN);
    }

    @Test
    void addIndexShouldForceDdlType() {
        rest.addIndex(request());
        assertExecutedWith(DdlType.ADD_INDEX);
    }

    @Test
    void dropIndexShouldForceDdlType() {
        rest.dropIndex(request());
        assertExecutedWith(DdlType.DROP_INDEX);
    }

    @Test
    void renameTableShouldForceDdlType() {
        rest.renameTable(request());
        assertExecutedWith(DdlType.RENAME_TABLE);
    }

    @Test
    void commentTableShouldForceDdlType() {
        rest.commentTable(request());
        assertExecutedWith(DdlType.COMMENT_TABLE);
    }

    @Test
    void commentColumnShouldForceDdlType() {
        rest.commentColumn(request());
        assertExecutedWith(DdlType.COMMENT_COLUMN);
    }

    @Test
    void previewShouldReturnPreview() {
        DdlPreview preview = new DdlPreview();
        preview.setDdl("ALTER TABLE `t1` ADD COLUMN `a` int");
        whenPreview(preview);
        DdlPreview result = rest.preview(request()).getData();
        assertEquals("ALTER TABLE `t1` ADD COLUMN `a` int", result.getDdl());
    }

    private void whenPreview(DdlPreview preview) {
        org.mockito.Mockito.when(ddlService.preview(org.mockito.ArgumentMatchers.any(DdlRequest.class))).thenAnswer(
            (Answer<DdlPreview>) inv -> preview);
    }

    @Test
    void executeDdlShouldForwardParams() {
        DdlExecuteRequest request = new DdlExecuteRequest();
        request.setDatasourceId(1L);
        request.setSchemaName("demo");
        request.setDdl("ALTER TABLE `demo`.`t1` ADD COLUMN `a` int");
        request.setConfirmDangerous(Boolean.TRUE);

        assertEquals(R.ok().getCode(), rest.executeDdl(request).getCode());
        verify(ddlService).executeDdl(1L, "demo", "ALTER TABLE `demo`.`t1` ADD COLUMN `a` int", Boolean.TRUE);
    }
}
