package com.wkclz.micro.dbview.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.dbview.bean.entity.DbviewDatasourcePermission;
import com.wkclz.micro.dbview.bean.req.PermissionCreateReq;
import com.wkclz.micro.dbview.bean.req.PermissionPageReq;
import com.wkclz.micro.dbview.bean.req.PermissionRemoveReq;
import com.wkclz.micro.dbview.bean.req.PermissionUpdateReq;
import com.wkclz.micro.dbview.bean.resp.PermissionResp;
import com.wkclz.micro.dbview.service.DbviewDatasourcePermissionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 权限 REST 单元测试：参数转发与 Resp 组装
 */
@ExtendWith(MockitoExtension.class)
class PermissionRestTest {

    @Mock
    private DbviewDatasourcePermissionService permissionService;

    @InjectMocks
    private PermissionRest rest;

    private DbviewDatasourcePermission entity() {
        DbviewDatasourcePermission entity = new DbviewDatasourcePermission();
        entity.setId(1L);
        entity.setDatasourceId(2L);
        entity.setUserCode("U1");
        entity.setPermissionLevel("READ_ONLY");
        return entity;
    }

    @Test
    void pageShouldConvertToResp() {
        when(permissionService.getPermissionPage(any(DbviewDatasourcePermission.class)))
            .thenReturn(PageData.of(List.of(entity()), 1L));

        R<PageData<PermissionResp>> result = rest.page(new PermissionPageReq());
        assertEquals(1, result.getData().getRecords().size());
        assertEquals("U1", result.getData().getRecords().get(0).getUserCode());
    }

    @Test
    void createShouldForwardAndConvert() {
        when(permissionService.create(any(DbviewDatasourcePermission.class))).thenAnswer(inv -> inv.getArgument(0));
        PermissionCreateReq req = new PermissionCreateReq();
        req.setDatasourceId(2L);
        req.setUserCode("U1");
        req.setPermissionLevel("READ_ONLY");

        R<PermissionResp> result = rest.create(req);
        assertEquals("READ_ONLY", result.getData().getPermissionLevel());
        verify(permissionService).create(any(DbviewDatasourcePermission.class));
    }

    @Test
    void updateShouldForwardAndConvert() {
        when(permissionService.update(any(DbviewDatasourcePermission.class))).thenAnswer(inv -> inv.getArgument(0));
        PermissionUpdateReq req = new PermissionUpdateReq();
        req.setId(1L);
        req.setDatasourceId(2L);
        req.setUserCode("U1");
        req.setPermissionLevel("DDL");

        R<PermissionResp> result = rest.update(req);
        assertEquals("DDL", result.getData().getPermissionLevel());
    }

    @Test
    void removeShouldForwardId() {
        PermissionRemoveReq req = new PermissionRemoveReq();
        req.setId(9L);
        assertEquals(1, rest.remove(req).getData());
        verify(permissionService).remove(org.mockito.ArgumentMatchers.argThat(arg -> Long.valueOf(9L).equals(arg.getId())));
    }

    @Test
    void myPermissionsShouldConvertList() {
        when(permissionService.getMyPermissions()).thenReturn(List.of(entity()));
        R<List<PermissionResp>> result = rest.myPermissions();
        assertEquals(1, result.getData().size());
        assertEquals("READ_ONLY", result.getData().get(0).getPermissionLevel());
    }
}
