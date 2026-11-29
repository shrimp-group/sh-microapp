package com.wkclz.micro.wxapp.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.wxapp.bean.entity.WxappConfig;
import com.wkclz.micro.wxapp.bean.req.WxappConfigCreateReq;
import com.wkclz.micro.wxapp.bean.req.WxappConfigInfoReq;
import com.wkclz.micro.wxapp.bean.req.WxappConfigPageReq;
import com.wkclz.micro.wxapp.bean.req.WxappConfigRemoveReq;
import com.wkclz.micro.wxapp.bean.req.WxappConfigUpdateReq;
import com.wkclz.micro.wxapp.bean.resp.WxappConfigPageResp;
import com.wkclz.micro.wxapp.bean.resp.WxappConfigResp;
import com.wkclz.micro.wxapp.service.WxappConfigService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 小程序配置 REST 单元测试（mockStatic 登录态 + mock Service）
 */
@ExtendWith(MockitoExtension.class)
class WxappConfigRestTest {

    @Mock
    private WxappConfigService wxappConfigService;

    @InjectMocks
    private WxappConfigRest rest;

    private WxappConfig config() {
        WxappConfig config = new WxappConfig();
        config.setId(1L);
        config.setTenantCode("T1");
        config.setAppId("wx0123456789abcdef01");
        return config;
    }

    @Test
    void pageShouldForceTenantAndConvertRecords() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn("T1");
            when(wxappConfigService.getConfigPage(any(WxappConfig.class)))
                .thenReturn(PageData.of(List.of(config()), 1L, 1L, 10L));

            R<PageData<WxappConfigPageResp>> result = rest.wxappConfigPage(new WxappConfigPageReq());

            assertEquals(1, result.getData().getRecords().size());
            assertEquals("wx0123456789abcdef01", result.getData().getRecords().get(0).getAppId());
            ArgumentCaptor<WxappConfig> captor = ArgumentCaptor.forClass(WxappConfig.class);
            verify(wxappConfigService).getConfigPage(captor.capture());
            assertEquals("T1", captor.getValue().getTenantCode());
        }
    }

    @Test
    void infoShouldForceTenantAndReturnResp() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn("T1");
            when(wxappConfigService.getConfigInfo(any(WxappConfig.class))).thenReturn(config());

            WxappConfigInfoReq req = new WxappConfigInfoReq();
            req.setId(1L);
            R<WxappConfigResp> result = rest.wxappConfigInfo(req);

            assertEquals("wx0123456789abcdef01", result.getData().getAppId());
            ArgumentCaptor<WxappConfig> captor = ArgumentCaptor.forClass(WxappConfig.class);
            verify(wxappConfigService).getConfigInfo(captor.capture());
            assertEquals(1L, captor.getValue().getId());
            assertEquals("T1", captor.getValue().getTenantCode());
        }
    }

    @Test
    void createShouldForceTenantAndReturnResp() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn("T1");
            when(wxappConfigService.create(any(WxappConfig.class))).thenReturn(config());

            WxappConfigCreateReq req = new WxappConfigCreateReq();
            req.setAppId("wx0123456789abcdef01");
            R<WxappConfigResp> result = rest.wxappConfigCreate(req);

            assertEquals("wx0123456789abcdef01", result.getData().getAppId());
            ArgumentCaptor<WxappConfig> captor = ArgumentCaptor.forClass(WxappConfig.class);
            verify(wxappConfigService).create(captor.capture());
            assertEquals("T1", captor.getValue().getTenantCode());
        }
    }

    @Test
    void updateShouldReturnResp() {
        when(wxappConfigService.update(any(WxappConfig.class))).thenReturn(config());

        WxappConfigUpdateReq req = new WxappConfigUpdateReq();
        req.setId(1L);
        req.setAppId("wx0123456789abcdef01");
        R<WxappConfigResp> result = rest.wxappConfigUpdate(req);

        assertEquals(1L, result.getData().getId());
        verify(wxappConfigService).update(any(WxappConfig.class));
    }

    @Test
    void removeShouldDelegateToDeleteById() {
        WxappConfigRemoveReq req = new WxappConfigRemoveReq();
        req.setId(1L);
        req.setIds(List.of(1L, 2L));

        R<Integer> result = rest.wxappConfigRemove(req);

        assertEquals(1, result.getData());
        ArgumentCaptor<WxappConfig> captor = ArgumentCaptor.forClass(WxappConfig.class);
        verify(wxappConfigService).deleteById(captor.capture());
        assertEquals(1L, captor.getValue().getId());
        assertEquals(List.of(1L, 2L), captor.getValue().getIds());
    }

}
