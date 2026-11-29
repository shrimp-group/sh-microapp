package com.wkclz.micro.pay.rest;

import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.pay.bean.dto.PayAlipayConfigDto;
import com.wkclz.micro.pay.bean.entity.PayAlipayConfig;
import com.wkclz.micro.pay.bean.req.AlipayConfigCreateReq;
import com.wkclz.micro.pay.bean.req.AlipayConfigInfoReq;
import com.wkclz.micro.pay.bean.req.AlipayConfigRemoveReq;
import com.wkclz.micro.pay.bean.req.AlipayConfigUpdateReq;
import com.wkclz.micro.pay.cache.AlipayClientCache;
import com.wkclz.micro.pay.rest.config.AlipayConfigRest;
import com.wkclz.micro.pay.service.PayAlipayConfigService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 支付宝配置 REST 单元测试（Service/Cache 全部 mock）
 */
@ExtendWith(MockitoExtension.class)
class AlipayConfigRestTest {

    @Mock
    private AlipayClientCache alipayClientCache;
    @Mock
    private PayAlipayConfigService payAlipayConfigService;

    @InjectMocks
    private AlipayConfigRest rest;

    private MockedStatic<IdentityContext> identity() {
        MockedStatic<IdentityContext> mocked = Mockito.mockStatic(IdentityContext.class);
        mocked.when(IdentityContext::getTenantCode).thenReturn("T001");
        return mocked;
    }

    @Test
    void shouldReturnConfigPage() {
        PayAlipayConfigDto dto = new PayAlipayConfigDto();
        dto.setAppId("app-1");
        when(payAlipayConfigService.getAlipayConfigPage(any()))
            .thenReturn(com.wkclz.core.base.PageData.of(List.of(dto), 1L, 1L, 10L));

        try (MockedStatic<IdentityContext> ignored = identity()) {
            R<com.wkclz.core.base.PageData<com.wkclz.micro.pay.bean.resp.AlipayConfigPageResp>> result =
                rest.payAlipayConfigPage(new com.wkclz.micro.pay.bean.req.AlipayConfigPageReq());
            assertEquals(200, result.getCode());
            assertEquals(1, result.getData().getRecords().size());
        }
    }

    @Test
    void shouldReturnConfigInfo() {
        AlipayConfigInfoReq req = new AlipayConfigInfoReq();
        req.setId(1L);
        PayAlipayConfig entity = new PayAlipayConfig();
        entity.setId(1L);
        entity.setAppId("app-1");
        when(payAlipayConfigService.getDetail(any())).thenReturn(entity);

        try (MockedStatic<IdentityContext> ignored = identity()) {
            R<com.wkclz.micro.pay.bean.resp.AlipayConfigInfoResp> result = rest.payAlipayConfigInfo(req);
            assertEquals(200, result.getCode());
            assertEquals("app-1", result.getData().getAppId());
        }
    }

    @Test
    void shouldCreateConfigWithDefaults() {
        AlipayConfigCreateReq req = new AlipayConfigCreateReq();
        PayAlipayConfig entity = new PayAlipayConfig();
        entity.setId(1L);
        entity.setAppId("app-1");
        when(payAlipayConfigService.create(any())).thenReturn(entity);

        try (MockedStatic<IdentityContext> ignored = identity()) {
            R<com.wkclz.micro.pay.bean.resp.AlipayConfigCreateResp> result = rest.payAlipayConfigCreate(req);
            assertEquals(200, result.getCode());
            org.mockito.ArgumentCaptor<PayAlipayConfig> captor =
                org.mockito.ArgumentCaptor.forClass(PayAlipayConfig.class);
            verify(payAlipayConfigService).create(captor.capture());
            assertEquals("T001", captor.getValue().getTenantCode());
            assertEquals(1, req.getIsProd());
        }
    }

    @Test
    void shouldUpdateConfigAndClearCache() {
        AlipayConfigUpdateReq req = new AlipayConfigUpdateReq();
        // isProd / tenantCode 均为空时走默认值兜底
        PayAlipayConfig entity = new PayAlipayConfig();
        entity.setId(1L);
        when(payAlipayConfigService.update(any())).thenReturn(entity);

        try (MockedStatic<IdentityContext> ignored = identity()) {
            R<com.wkclz.micro.pay.bean.resp.AlipayConfigUpdateResp> result = rest.payAlipayConfigUpdate(req);
            assertEquals(200, result.getCode());
            assertEquals(1, req.getIsProd());
            org.mockito.ArgumentCaptor<PayAlipayConfig> captor =
                org.mockito.ArgumentCaptor.forClass(PayAlipayConfig.class);
            verify(payAlipayConfigService).update(captor.capture());
            assertEquals("T001", captor.getValue().getTenantCode());
            verify(alipayClientCache).clearCache();
        }
    }

    @Test
    void shouldRemoveConfigAndClearCache() {
        AlipayConfigRemoveReq req = new AlipayConfigRemoveReq();
        req.setId(1L);
        Mockito.when(payAlipayConfigService.deleteById(1L)).thenReturn(1);

        R<Integer> result = rest.payAlipayConfigRemove(req);

        assertEquals(200, result.getCode());
        assertEquals(1, result.getData());
        verify(alipayClientCache).clearCache();
    }

}
