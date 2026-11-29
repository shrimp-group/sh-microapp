package com.wkclz.micro.wxapp.config;

import cn.binarywang.wx.miniapp.api.WxMaMediaService;
import cn.binarywang.wx.miniapp.api.WxMaMsgService;
import cn.binarywang.wx.miniapp.api.WxMaQrcodeService;
import cn.binarywang.wx.miniapp.api.WxMaService;
import cn.binarywang.wx.miniapp.bean.WxMaMessage;
import cn.binarywang.wx.miniapp.message.WxMaMessageHandler;
import cn.binarywang.wx.miniapp.message.WxMaMessageRouter;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.wxapp.bean.vo.WxMaAppInfo;
import com.wkclz.micro.wxapp.service.WxappConfigService;
import me.chanjar.weixin.common.bean.result.WxMediaUploadResult;
import me.chanjar.weixin.common.error.WxErrorException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 微信小程序多租户配置单元测试
 * 覆盖：service/router 的 appid 与租户两条获取路径（缓存命中/未命中初始化/异常分支），
 * 以及 5 个消息 handler 的 lambda 主体（反射调用）
 */
@ExtendWith(MockitoExtension.class)
class WxMaConfigurationTest {

    private static final String TENANT = "T1";
    private static final String APP_ID = "wx0123456789abcdef01";

    @Mock
    private WxappConfigService wxappConfigService;

    private WxMaConfiguration configuration;

    @BeforeEach
    void setUp() throws Exception {
        configuration = new WxMaConfiguration();
        ReflectionTestUtils.setField(configuration, "wxappConfigService", wxappConfigService);
        clearStaticMaps();
    }

    @AfterEach
    void tearDown() throws Exception {
        // 静态 Map 为进程级状态，测试间必须清理避免串扰
        clearStaticMaps();
    }

    private void clearStaticMaps() throws Exception {
        for (String name : List.of("MA_TENANT_SERVICES", "ROUTERS", "MA_APPID_TENANT")) {
            Field field = WxMaConfiguration.class.getDeclaredField(name);
            field.setAccessible(true);
            ((Map<?, ?>) field.get(null)).clear();
        }
    }

    private WxMaAppInfo appInfo() {
        WxMaAppInfo info = new WxMaAppInfo();
        info.setTenantCode(TENANT);
        info.setAppId(APP_ID);
        info.setAppSecret("secret");
        info.setAppToken("token");
        info.setAesKey("aes");
        return info;
    }

    private WxMaMessage message() {
        WxMaMessage message = new WxMaMessage();
        message.setFromUser("user");
        return message;
    }

    // ---------- getMaService ----------

    @Test
    void getMaServiceShouldRejectBlankAppId() {
        assertThrows(ValidationException.class, () -> configuration.getMaService(null));
        assertThrows(ValidationException.class, () -> configuration.getMaService(" "));
    }

    @Test
    void getMaServiceShouldInitByAppIdThenCacheHit() {
        try (var identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn(TENANT);
            when(wxappConfigService.getWxMaAppInfo(any(WxMaAppInfo.class))).thenReturn(appInfo());

            WxMaService first = configuration.getMaService(APP_ID);
            WxMaService second = configuration.getMaService(APP_ID);

            assertNotNull(first);
            assertSame(first, second);
            verify(wxappConfigService, times(1)).getWxMaAppInfo(any(WxMaAppInfo.class));
        }
    }

    @Test
    void getMaServiceShouldThrowWhenConfigMissing() {
        try (var identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn(TENANT);
            when(wxappConfigService.getWxMaAppInfo(any(WxMaAppInfo.class))).thenReturn(null);

            assertThrows(ValidationException.class, () -> configuration.getMaService(APP_ID));
        }
    }

    @Test
    void getMaServiceShouldThrowWhenTenantBlank() {
        try (var identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn("");

            assertThrows(IllegalArgumentException.class, () -> configuration.getMaService());
        }
    }

    @Test
    void getMaServiceShouldInitByTenantContext() {
        try (var identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn(TENANT);
            when(wxappConfigService.getWxMaAppInfo(any(WxMaAppInfo.class))).thenReturn(appInfo());

            WxMaService service = configuration.getMaService();

            assertNotNull(service);
        }
    }

    // ---------- getRouter ----------

    @Test
    void getRouterShouldRejectBlankAppId() {
        assertThrows(ValidationException.class, () -> configuration.getRouter(null));
        assertThrows(ValidationException.class, () -> configuration.getRouter(" "));
    }

    @Test
    void getRouterShouldInitByAppIdThenCacheHit() {
        try (var identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn(TENANT);
            when(wxappConfigService.getWxMaAppInfo(any(WxMaAppInfo.class))).thenReturn(appInfo());

            WxMaMessageRouter first = configuration.getRouter(APP_ID);
            WxMaMessageRouter second = configuration.getRouter(APP_ID);

            assertNotNull(first);
            assertSame(first, second);
            verify(wxappConfigService, times(1)).getWxMaAppInfo(any(WxMaAppInfo.class));
        }
    }

    @Test
    void getRouterShouldThrowWhenTenantBlank() {
        try (var identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn(null);

            assertThrows(IllegalArgumentException.class, () -> configuration.getRouter());
        }
    }

    @Test
    void getRouterShouldInitByTenantContext() {
        try (var identity = org.mockito.Mockito.mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn(TENANT);
            when(wxappConfigService.getWxMaAppInfo(any(WxMaAppInfo.class))).thenReturn(appInfo());

            WxMaMessageRouter router = configuration.getRouter();

            assertNotNull(router);
        }
    }

    // ---------- 消息 handler ----------

    @Test
    void templateMsgHandlerShouldReturnNull() throws Exception {
        WxMaService service = mock(WxMaService.class);
        assertNull(invokeHandler("templateMsgHandler", message(), service));
    }

    @Test
    void logHandlerShouldReplyKefuText() throws Exception {
        WxMaService service = mock(WxMaService.class);
        WxMaMsgService msgService = mock(WxMaMsgService.class);
        when(service.getMsgService()).thenReturn(msgService);

        assertNull(invokeHandler("logHandler", message(), service));

        verify(msgService).sendKefuMsg(any());
    }

    @Test
    void textHandlerShouldReplyKefuText() throws Exception {
        WxMaService service = mock(WxMaService.class);
        WxMaMsgService msgService = mock(WxMaMsgService.class);
        when(service.getMsgService()).thenReturn(msgService);

        assertNull(invokeHandler("textHandler", message(), service));

        verify(msgService).sendKefuMsg(any());
    }

    @Test
    void picHandlerShouldUploadImageAndReply() throws Exception {
        WxMaService service = mock(WxMaService.class);
        WxMaMediaService mediaService = mock(WxMaMediaService.class);
        WxMaMsgService msgService = mock(WxMaMsgService.class);
        when(service.getMediaService()).thenReturn(mediaService);
        when(service.getMsgService()).thenReturn(msgService);
        WxMediaUploadResult uploadResult = new WxMediaUploadResult();
        uploadResult.setMediaId("m1");
        when(mediaService.uploadMedia(anyString(), anyString(), any())).thenReturn(uploadResult);

        assertNull(invokeHandler("picHandler", message(), service));

        verify(msgService).sendKefuMsg(any());
    }

    @Test
    void picHandlerShouldSwallowUploadError() throws Exception {
        WxMaService service = mock(WxMaService.class);
        WxMaMediaService mediaService = mock(WxMaMediaService.class);
        when(service.getMediaService()).thenReturn(mediaService);
        when(mediaService.uploadMedia(anyString(), anyString(), any()))
            .thenThrow(new WxErrorException("boom"));

        assertNull(invokeHandler("picHandler", message(), service));
    }

    @Test
    void qrcodeHandlerShouldUploadQrcodeAndReply() throws Exception {
        WxMaService service = mock(WxMaService.class);
        WxMaQrcodeService qrcodeService = mock(WxMaQrcodeService.class);
        WxMaMediaService mediaService = mock(WxMaMediaService.class);
        WxMaMsgService msgService = mock(WxMaMsgService.class);
        when(service.getQrcodeService()).thenReturn(qrcodeService);
        when(service.getMediaService()).thenReturn(mediaService);
        when(service.getMsgService()).thenReturn(msgService);
        File qrcode = Files.createTempFile("qrcode", ".png").toFile();
        when(qrcodeService.createQrcode(eq("123"), eq(430))).thenReturn(qrcode);
        WxMediaUploadResult uploadResult = new WxMediaUploadResult();
        uploadResult.setMediaId("m2");
        when(mediaService.uploadMedia(anyString(), any(File.class))).thenReturn(uploadResult);

        assertNull(invokeHandler("qrcodeHandler", message(), service));

        verify(msgService).sendKefuMsg(any());
    }

    @Test
    void qrcodeHandlerShouldSwallowCreateError() throws Exception {
        WxMaService service = mock(WxMaService.class);
        WxMaQrcodeService qrcodeService = mock(WxMaQrcodeService.class);
        when(service.getQrcodeService()).thenReturn(qrcodeService);
        when(qrcodeService.createQrcode(eq("123"), eq(430)))
            .thenThrow(new WxErrorException("boom"));

        assertNull(invokeHandler("qrcodeHandler", message(), service));
    }

    private Object invokeHandler(String fieldName, WxMaMessage message, WxMaService service) throws Exception {
        Field field = WxMaConfiguration.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        WxMaMessageHandler handler = (WxMaMessageHandler) field.get(configuration);
        return handler.handle(message, new HashMap<>(), service, null);
    }

}
