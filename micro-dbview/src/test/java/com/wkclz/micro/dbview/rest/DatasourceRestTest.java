package com.wkclz.micro.dbview.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.dbview.bean.entity.DbviewDatasource;
import com.wkclz.micro.dbview.bean.req.DatasourceCreateReq;
import com.wkclz.micro.dbview.bean.req.DatasourceInfoReq;
import com.wkclz.micro.dbview.bean.req.DatasourcePageReq;
import com.wkclz.micro.dbview.bean.req.DatasourceRemoveReq;
import com.wkclz.micro.dbview.bean.req.DatasourceTestConnectionReq;
import com.wkclz.micro.dbview.bean.req.DatasourceUpdateReq;
import com.wkclz.micro.dbview.bean.resp.DatasourcePageResp;
import com.wkclz.micro.dbview.bean.resp.DatasourceResp;
import com.wkclz.micro.dbview.service.DbviewConnectionService;
import com.wkclz.micro.dbview.service.DbviewDatasourceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据源 REST 单元测试：参数转发与 Resp 组装
 */
@ExtendWith(MockitoExtension.class)
class DatasourceRestTest {

    @Mock
    private DbviewDatasourceService datasourceService;

    @Mock
    private DbviewConnectionService connectionService;

    @InjectMocks
    private DatasourceRest rest;

    private DbviewDatasource entity() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setId(1L);
        entity.setDatasourceName("ds1");
        entity.setHost("127.0.0.1");
        entity.setPort(3306);
        entity.setJdbcUrl("jdbc:mysql://127.0.0.1:3306/db");
        entity.setUsername("root");
        entity.setPassword("enc");
        entity.setStatus(1);
        return entity;
    }

    @Test
    void pageShouldConvertToPageResp() {
        when(datasourceService.getDatasourcePage(any(DbviewDatasource.class)))
            .thenReturn(PageData.of(List.of(entity()), 1L));

        R<PageData<DatasourcePageResp>> result = rest.page(new DatasourcePageReq());
        assertEquals(1, result.getData().getRecords().size());
        assertEquals("ds1", result.getData().getRecords().get(0).getDatasourceName());
    }

    @Test
    void infoShouldReturnDatasourceResp() {
        when(datasourceService.selectById(1L)).thenReturn(entity());
        DatasourceInfoReq req = new DatasourceInfoReq();
        req.setId(1L);

        R<DatasourceResp> result = rest.info(req);
        assertEquals("ds1", result.getData().getDatasourceName());
        assertEquals("root", result.getData().getUsername());
    }

    @Test
    void createShouldForwardAndConvert() {
        when(datasourceService.create(any(DbviewDatasource.class))).thenAnswer(inv -> inv.getArgument(0));
        DatasourceCreateReq req = new DatasourceCreateReq();
        req.setDatasourceName("ds2");
        req.setHost("127.0.0.2");
        req.setPort(3307);
        req.setUsername("u");
        req.setPassword("p");

        R<DatasourceResp> result = rest.create(req);
        assertEquals("ds2", result.getData().getDatasourceName());
        verify(datasourceService).create(org.mockito.ArgumentMatchers.argThat(arg ->
            "ds2".equals(arg.getDatasourceName()) && Integer.valueOf(3307).equals(arg.getPort())));
    }

    @Test
    void updateShouldForwardAndConvert() {
        when(datasourceService.update(any(DbviewDatasource.class))).thenAnswer(inv -> inv.getArgument(0));
        DatasourceUpdateReq req = new DatasourceUpdateReq();
        req.setId(1L);
        req.setDatasourceName("ds1");
        req.setHost("127.0.0.1");
        req.setUsername("u");
        req.setPassword("p");

        R<DatasourceResp> result = rest.update(req);
        assertEquals("ds1", result.getData().getDatasourceName());
    }

    @Test
    void removeShouldForwardId() {
        DatasourceRemoveReq req = new DatasourceRemoveReq();
        req.setId(9L);
        R<Integer> result = rest.remove(req);
        assertEquals(1, result.getData());
        verify(datasourceService).remove(org.mockito.ArgumentMatchers.argThat(arg -> Long.valueOf(9L).equals(arg.getId())));
    }

    @Test
    void optionsShouldReturnList() {
        when(datasourceService.getDatasourceOptions()).thenReturn(List.of("a", "b"));
        assertEquals(List.of("a", "b"), rest.options().getData());
    }

    @Test
    void testConnectionShouldUseIdWhenPresent() {
        when(connectionService.testConnection(3L)).thenReturn(true);
        DatasourceTestConnectionReq req = new DatasourceTestConnectionReq();
        req.setId(3L);
        assertTrue(rest.testConnection(req).getData());
    }

    @Test
    void testConnectionShouldUseEntityWhenIdAbsent() {
        when(connectionService.testConnection(any(DbviewDatasource.class))).thenReturn(false);
        DatasourceTestConnectionReq req = new DatasourceTestConnectionReq();
        req.setJdbcUrl("jdbc:mysql://127.0.0.1:3306/x");
        req.setUsername("u");
        req.setPassword("p");
        assertEquals(Boolean.FALSE, rest.testConnection(req).getData());
    }
}
