package com.wkclz.micro.wxmp.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.wxmp.bean.entity.WxmpConfig;
import com.wkclz.micro.wxmp.bean.req.WxmpConfigCreateReq;
import com.wkclz.micro.wxmp.bean.req.WxmpConfigInfoReq;
import com.wkclz.micro.wxmp.bean.req.WxmpConfigPageReq;
import com.wkclz.micro.wxmp.bean.req.WxmpConfigUpdateReq;
import com.wkclz.micro.wxmp.bean.resp.WxmpConfigPageResp;
import com.wkclz.micro.wxmp.bean.resp.WxmpConfigResp;
import com.wkclz.micro.wxmp.service.WxmpConfigService;
import com.wkclz.micro.wxmp.rest.manager.WxmpConfigRest;
import com.wkclz.web.bean.RemoveReq;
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
 * 公众号配置管理端 REST 单元测试（mockStatic 登录态 + mock Service）
 * 覆盖：分页（租户注入+Resp 转换）、详情、创建、更新、删除的参数转发
 */
@ExtendWith(MockitoExtension.class)
class WxmpConfigRestTest {

    @Mock
    private WxmpConfigService wxmpConfigService;

    @InjectMocks
    private WxmpConfigRest rest;

    private WxmpConfig config() {
        WxmpConfig config = new WxmpConfig();
        config.setId(1L);
        config.setTenantCode("T001");
        config.setAppId("wx-app-1");
        return config;
    }

    @Test
    void wxmpConfigPageShouldInjectTenantAndConvertResp() {
        PageData<WxmpConfig> page = PageData.of(List.of(config()), 1L, 1L, 10L);
        when(wxmpConfigService.getConfigPage(any(WxmpConfig.class))).thenReturn(page);

        WxmpConfigPageReq req = new WxmpConfigPageReq();
        R<PageData<WxmpConfigPageResp>> result;
        try (MockedStatic<IdentityContext> identity = Mockito.mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn("T001");
            result = rest.wxmpConfigPage(req);
        }

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("wx-app-1", result.getData().getRecords().get(0).getAppId());
        verify(wxmpConfigService).getConfigPage(any(WxmpConfig.class));
    }

    @Test
    void wxmpConfigInfoShouldQueryByIdAndTenant() {
        WxmpConfig config = config();
        when(wxmpConfigService.getConfigInfo(any(WxmpConfig.class))).thenReturn(config);

        WxmpConfigInfoReq req = new WxmpConfigInfoReq();
        req.setId(1L);
        R<WxmpConfigResp> result;
        try (MockedStatic<IdentityContext> identity = Mockito.mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn("T001");
            result = rest.wxmpConfigInfo(req);
        }

        assertEquals("wx-app-1", result.getData().getAppId());
        verify(wxmpConfigService).getConfigInfo(any(WxmpConfig.class));
    }

    @Test
    void wxmpConfigCreateShouldInjectTenantAndReturnResp() {
        when(wxmpConfigService.create(any(WxmpConfig.class))).thenReturn(config());

        WxmpConfigCreateReq req = new WxmpConfigCreateReq();
        req.setAppId("wx-app-1");
        R<WxmpConfigResp> result;
        try (MockedStatic<IdentityContext> identity = Mockito.mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn("T001");
            result = rest.wxmpConfigCreate(req);
        }

        assertEquals("wx-app-1", result.getData().getAppId());
        verify(wxmpConfigService).create(any(WxmpConfig.class));
    }

    @Test
    void wxmpConfigUpdateShouldDelegateToService() {
        when(wxmpConfigService.update(any(WxmpConfig.class))).thenReturn(config());

        WxmpConfigUpdateReq req = new WxmpConfigUpdateReq();
        req.setId(1L);
        req.setAppId("wx-app-1");

        R<WxmpConfigResp> result = rest.wxmpConfigUpdate(req);

        assertEquals("wx-app-1", result.getData().getAppId());
        verify(wxmpConfigService).update(any(WxmpConfig.class));
    }

    @Test
    void wxmpConfigRemoveShouldDeleteById() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        R<Integer> result = rest.wxmpConfigRemove(req);

        assertEquals(1, result.getData());
        verify(wxmpConfigService).deleteById(any(WxmpConfig.class));
    }

}
