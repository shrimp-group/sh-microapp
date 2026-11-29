package com.wkclz.micro.wxmp.config;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.wxmp.bean.dto.WxMpAppInfo;
import com.wkclz.micro.wxmp.handler.KfSessionHandler;
import com.wkclz.micro.wxmp.handler.LocationHandler;
import com.wkclz.micro.wxmp.handler.LogHandler;
import com.wkclz.micro.wxmp.handler.MenuHandler;
import com.wkclz.micro.wxmp.handler.MsgHandler;
import com.wkclz.micro.wxmp.handler.NullHandler;
import com.wkclz.micro.wxmp.handler.ScanHandler;
import com.wkclz.micro.wxmp.handler.StoreCheckNotifyHandler;
import com.wkclz.micro.wxmp.handler.SubscribeHandler;
import com.wkclz.micro.wxmp.handler.UnsubscribeHandler;
import com.wkclz.micro.wxmp.service.WxmpConfigService;
import me.chanjar.weixin.mp.api.WxMpMessageRouter;
import me.chanjar.weixin.mp.api.WxMpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 公众号配置中心单元测试（纯 Mockito）
 * 覆盖：appid 空参、首次初始化、缓存命中、配置缺失抛错、消息路由构建
 */
@ExtendWith(MockitoExtension.class)
class WxMpConfigurationTest {

    @Mock
    private WxmpConfigService wxmpConfigService;

    private WxMpConfiguration configuration;

    @BeforeEach
    void setUp() {
        configuration = new WxMpConfiguration(
            new LogHandler(), new MsgHandler(), new NullHandler(), new MenuHandler(),
            new ScanHandler(), new LocationHandler(), new SubscribeHandler(),
            new KfSessionHandler(), new UnsubscribeHandler(), new StoreCheckNotifyHandler(),
            wxmpConfigService);
    }

    private WxMpAppInfo appInfo(String appId) {
        WxMpAppInfo info = new WxMpAppInfo();
        info.setAppId(appId);
        info.setAppSecret("secret");
        info.setMpToken("token");
        info.setAesKey("aes");
        return info;
    }

    @Test
    void getMpServiceShouldThrowWhenAppIdBlank() {
        assertThrows(ValidationException.class, () -> configuration.getMpService(null));
        assertThrows(ValidationException.class, () -> configuration.getMpService(" "));
    }

    @Test
    void getMpServiceShouldInitAndCacheService() {
        when(wxmpConfigService.getWxMpAppInfo(any(WxMpAppInfo.class))).thenReturn(appInfo("wx-init-1"));

        WxMpService first = configuration.getMpService("wx-init-1");
        WxMpService second = configuration.getMpService("wx-init-1");

        assertNotNull(first);
        assertSame(first, second);
    }

    @Test
    void getMpServiceShouldThrowWhenConfigNotFound() {
        when(wxmpConfigService.getWxMpAppInfo(any(WxMpAppInfo.class))).thenReturn(null);

        assertThrows(ValidationException.class, () -> configuration.getMpService("wx-none-1"));
    }

    @Test
    void messageRouterShouldBuildRouterWithAllRules() {
        when(wxmpConfigService.getWxMpAppInfo(any(WxMpAppInfo.class))).thenReturn(appInfo("wx-router-1"));

        WxMpMessageRouter routerByAppId = configuration.messageRouter("wx-router-1");
        WxMpMessageRouter routerByService = configuration.messageRouter(configuration.getMpService("wx-router-1"));

        assertNotNull(routerByAppId);
        assertNotNull(routerByService);
        assertNotSame(routerByAppId, routerByService);
    }

}
