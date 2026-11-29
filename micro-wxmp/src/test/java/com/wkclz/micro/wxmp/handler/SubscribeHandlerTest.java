package com.wkclz.micro.wxmp.handler;

import com.wkclz.micro.wxmp.bean.entity.WxmpUser;
import com.wkclz.micro.wxmp.handler.spi.SubscribeSpi;
import com.wkclz.micro.wxmp.service.WxmpUserService;
import me.chanjar.weixin.common.error.WxError;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.common.session.WxSessionManager;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.api.WxMpUserService;
import me.chanjar.weixin.mp.bean.message.WxMpXmlMessage;
import me.chanjar.weixin.mp.bean.message.WxMpXmlOutMessage;
import me.chanjar.weixin.mp.bean.result.WxMpUser;
import me.chanjar.weixin.mp.config.WxMpConfigStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 关注事件处理器单元测试
 * 覆盖：用户信息拉取成功（含/不含 privileges）、无权限 48001、其他微信异常、
 * 用户信息为空、无 SPI、SPI 正常/异常
 */
@ExtendWith(MockitoExtension.class)
class SubscribeHandlerTest {

    @Mock
    private SubscribeSpi subscribeSpi;
    @Mock
    private WxmpUserService wxmpUserService;
    @Mock
    private WxMpService weixinService;
    @Mock
    private WxMpUserService mpUserService;
    @Mock
    private WxMpConfigStorage configStorage;
    @Mock
    private WxSessionManager sessionManager;

    private SubscribeHandler handler;

    private final Map<String, Object> context = Map.of();

    @BeforeEach
    void setUp() {
        handler = new SubscribeHandler();
        ReflectionTestUtils.setField(handler, "wxmpUserService", wxmpUserService);
        when(weixinService.getWxMpConfigStorage()).thenReturn(configStorage);
        when(configStorage.getAppId()).thenReturn("wx-app-1");
        when(weixinService.getUserService()).thenReturn(mpUserService);
    }

    private WxMpXmlMessage subscribeMessage() {
        WxMpXmlMessage message = new WxMpXmlMessage();
        message.setFromUser("openid-sub");
        return message;
    }

    @Test
    void handleShouldSubscribeUserWithPrivileges() throws Exception {
        WxMpUser wxUser = new WxMpUser();
        wxUser.setOpenId("openid-sub");
        wxUser.setUnionId("union-1");
        wxUser.setPrivileges(new String[]{"p1", "p2"});
        when(mpUserService.userInfo("openid-sub", null)).thenReturn(wxUser);

        assertNull(handler.handle(subscribeMessage(), context, weixinService, sessionManager));

        verify(wxmpUserService).userSubscribe(any(WxmpUser.class));
    }

    @Test
    void handleShouldSubscribeUserWithoutPrivileges() throws Exception {
        WxMpUser wxUser = new WxMpUser();
        wxUser.setOpenId("openid-sub");
        wxUser.setPrivileges(null);
        when(mpUserService.userInfo("openid-sub", null)).thenReturn(wxUser);

        assertNull(handler.handle(subscribeMessage(), context, weixinService, sessionManager));

        verify(wxmpUserService).userSubscribe(any(WxmpUser.class));
    }

    @Test
    void handleShouldContinueWhenUserInfoNull() throws Exception {
        when(mpUserService.userInfo("openid-sub", null)).thenReturn(null);

        assertNull(handler.handle(subscribeMessage(), context, weixinService, sessionManager));

        verify(wxmpUserService, never()).userSubscribe(any());
    }

    @Test
    void handleShouldReturnNullWhenNoUserInfoPermission() throws Exception {
        WxError error = WxError.builder().errorCode(48001).errorMsg("api unauthorized").build();
        when(mpUserService.userInfo("openid-sub", null)).thenThrow(new WxErrorException(error));

        assertNull(handler.handle(subscribeMessage(), context, weixinService, sessionManager));
    }

    @Test
    void handleShouldContinueOnOtherWechatError() throws Exception {
        WxError error = WxError.builder().errorCode(40001).errorMsg("invalid credential").build();
        when(mpUserService.userInfo("openid-sub", null)).thenThrow(new WxErrorException(error));

        assertNull(handler.handle(subscribeMessage(), context, weixinService, sessionManager));

        verify(wxmpUserService, never()).userSubscribe(any());
    }

    @Test
    void handleShouldReturnSpiResult() throws Exception {
        ReflectionTestUtils.setField(handler, "subscribeSpi", subscribeSpi);
        when(mpUserService.userInfo("openid-sub", null)).thenReturn(null);
        WxMpXmlMessage message = subscribeMessage();
        WxMpXmlOutMessage out = WxMpXmlOutMessage.TEXT().content("welcome").build();
        when(subscribeSpi.autoReply(message, context, weixinService, sessionManager)).thenReturn(out);

        assertSame(out, handler.handle(message, context, weixinService, sessionManager));
    }

    @Test
    void handleShouldReturnNullWhenSpiThrows() throws Exception {
        ReflectionTestUtils.setField(handler, "subscribeSpi", subscribeSpi);
        when(mpUserService.userInfo("openid-sub", null)).thenReturn(null);
        when(subscribeSpi.autoReply(any(), any(), any(), any())).thenThrow(new RuntimeException("spi error"));

        assertNull(handler.handle(subscribeMessage(), context, weixinService, sessionManager));
    }

}
