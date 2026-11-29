package com.wkclz.micro.pay.rest;

import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.pay.bean.dto.PayWxpayConfigDto;
import com.wkclz.micro.pay.bean.entity.PayWxpayConfig;
import com.wkclz.micro.pay.bean.req.WxpayConfigCreateReq;
import com.wkclz.micro.pay.bean.req.WxpayConfigInfoReq;
import com.wkclz.micro.pay.bean.req.WxpayConfigPageReq;
import com.wkclz.micro.pay.bean.req.WxpayConfigRemoveReq;
import com.wkclz.micro.pay.bean.req.WxpayConfigUpdateReq;
import com.wkclz.micro.pay.cache.WxpayClientCache;
import com.wkclz.micro.pay.rest.config.WxpayConfigRest;
import com.wkclz.micro.pay.service.PayWxpayConfigService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 微信支付配置 REST 单元测试（Service/Cache 全部 mock）
 */
@ExtendWith(MockitoExtension.class)
class WxpayConfigRestTest {

    @Mock
    private WxpayClientCache wxpayClientCache;
    @Mock
    private PayWxpayConfigService payWxpayConfigService;

    @InjectMocks
    private WxpayConfigRest rest;

    private MockedStatic<IdentityContext> identity() {
        MockedStatic<IdentityContext> mocked = Mockito.mockStatic(IdentityContext.class);
        mocked.when(IdentityContext::getTenantCode).thenReturn("T001");
        return mocked;
    }

    @Test
    void shouldReturnConfigPage() {
        PayWxpayConfigDto dto = new PayWxpayConfigDto();
        dto.setAppId("wx-app");
        when(payWxpayConfigService.getWxpayConfigPage(any()))
            .thenReturn(com.wkclz.core.base.PageData.of(List.of(dto), 1L, 1L, 10L));

        R<com.wkclz.core.base.PageData<com.wkclz.micro.pay.bean.resp.WxpayConfigPageResp>> result =
            rest.payWxpayConfigPage(new WxpayConfigPageReq());

        assertEquals(200, result.getCode());
        assertEquals(1, result.getData().getRecords().size());
    }

    @Test
    void shouldReturnConfigInfo() {
        WxpayConfigInfoReq req = new WxpayConfigInfoReq();
        req.setId(1L);
        PayWxpayConfig entity = new PayWxpayConfig();
        entity.setId(1L);
        entity.setAppId("wx-app");
        when(payWxpayConfigService.getDetail(any())).thenReturn(entity);

        try (MockedStatic<IdentityContext> ignored = identity()) {
            R<com.wkclz.micro.pay.bean.resp.WxpayConfigInfoResp> result = rest.payWxpayConfigInfo(req);
            assertEquals(200, result.getCode());
            assertEquals("wx-app", result.getData().getAppId());
        }
    }

    @Test
    void shouldCreateConfigWithTenantDefault() {
        WxpayConfigCreateReq req = new WxpayConfigCreateReq();
        PayWxpayConfig entity = new PayWxpayConfig();
        entity.setId(1L);
        when(payWxpayConfigService.create(any())).thenReturn(entity);

        try (MockedStatic<IdentityContext> ignored = identity()) {
            R<com.wkclz.micro.pay.bean.resp.WxpayConfigCreateResp> result = rest.payWxpayConfigCreate(req);
            assertEquals(200, result.getCode());
            org.mockito.ArgumentCaptor<PayWxpayConfig> captor =
                org.mockito.ArgumentCaptor.forClass(PayWxpayConfig.class);
            verify(payWxpayConfigService).create(captor.capture());
            assertEquals("T001", captor.getValue().getTenantCode());
        }
    }

    @Test
    void shouldUpdateConfigAndClearCache() {
        WxpayConfigUpdateReq req = new WxpayConfigUpdateReq();
        // tenantCode 为空时走登录上下文兜底
        PayWxpayConfig entity = new PayWxpayConfig();
        entity.setId(1L);
        when(payWxpayConfigService.update(any())).thenReturn(entity);

        try (MockedStatic<IdentityContext> ignored = identity()) {
            R<com.wkclz.micro.pay.bean.resp.WxpayConfigUpdateResp> result = rest.payWxpayConfigUpdate(req);
            assertEquals(200, result.getCode());
            org.mockito.ArgumentCaptor<PayWxpayConfig> captor =
                org.mockito.ArgumentCaptor.forClass(PayWxpayConfig.class);
            verify(payWxpayConfigService).update(captor.capture());
            assertEquals("T001", captor.getValue().getTenantCode());
            verify(wxpayClientCache).clearCache();
        }
    }

    @Test
    void shouldRemoveConfigAndClearCache() {
        WxpayConfigRemoveReq req = new WxpayConfigRemoveReq();
        req.setId(1L);

        R<Integer> result = rest.payWxpayConfigRemove(req);

        assertEquals(200, result.getCode());
        verify(payWxpayConfigService).deleteById(any(PayWxpayConfig.class));
        verify(wxpayClientCache).clearCache();
    }

    @Test
    void shouldRejectVerifyWhenSignBlank() {
        assertEquals("have no verify sign", rest.wxpayConfigVerify(new MockHttpServletRequest(), " "));
    }

    @Test
    void shouldRejectVerifyWhenSignNotFound() {
        when(payWxpayConfigService.selectOneByEntity(any())).thenReturn(null);
        assertEquals("error verify sign", rest.wxpayConfigVerify(new MockHttpServletRequest(), "sign-1"));
    }

    @Test
    void shouldReturnVerifySignWhenMatched() {
        PayWxpayConfig config = new PayWxpayConfig();
        config.setVerifySign("sign-1");
        when(payWxpayConfigService.selectOneByEntity(any())).thenReturn(config);
        assertEquals("sign-1", rest.wxpayConfigVerify(new MockHttpServletRequest(), "sign-1"));
    }

}
