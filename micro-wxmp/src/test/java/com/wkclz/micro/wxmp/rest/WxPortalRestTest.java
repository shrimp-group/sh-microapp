package com.wkclz.micro.wxmp.rest;

import com.wkclz.micro.wxmp.config.WxMpConfiguration;
import com.wkclz.micro.wxmp.rest.mp.WxPortalRest;
import me.chanjar.weixin.common.util.crypto.WxCryptUtil;
import me.chanjar.weixin.mp.api.WxMpMessageRouter;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.message.WxMpXmlOutMessage;
import me.chanjar.weixin.mp.config.impl.WxMpDefaultConfigImpl;
import me.chanjar.weixin.mp.util.crypto.WxMpCryptUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 微信消息回调入口单元测试（微信 SDK 一律 mock，加解密走 SDK 纯内存实现）
 * 覆盖：GET 验签（空参/无配置/验签成功失败）、POST 明文与 AES 消息、
 * 路由异常、未知加密方式
 */
@ExtendWith(MockitoExtension.class)
class WxPortalRestTest {

    private static final String PLAIN_XML = "<xml>\n<ToUserName><![CDATA[gh-1]]></ToUserName>\n"
        + "<FromUserName><![CDATA[openid-1]]></FromUserName>\n<CreateTime>1348831860</CreateTime>\n"
        + "<MsgType><![CDATA[text]]></MsgType>\n<Content><![CDATA[hello]]></Content>\n"
        + "<MsgId>1234567890123456</MsgId>\n</xml>";

    private static final String TOKEN = "test-token";
    private static final String AES_KEY = Base64.getEncoder()
        .encodeToString("1234567890123456789012345678901Z".getBytes(StandardCharsets.UTF_8));

    @Mock
    private WxMpConfiguration wxMpConfiguration;
    @Mock
    private WxMpService mpService;
    @Mock
    private WxMpMessageRouter messageRouter;

    private WxPortalRest rest;

    @BeforeEach
    void setUp() {
        rest = new WxPortalRest();
        ReflectionTestUtils.setField(rest, "wxMpConfiguration", wxMpConfiguration);
    }

    // ---------- GET 验签 ----------

    @Test
    void getShouldRejectBlankParams() {
        assertThrows(IllegalArgumentException.class,
            () -> rest.wxmpPortalAppidGet("wx-app-1", "", "t", "n", "echo"));
    }

    @Test
    void getShouldReturnHintWhenAppIdNotConfigured() {
        when(wxMpConfiguration.getMpService("wx-none")).thenReturn(null);

        String result = rest.wxmpPortalAppidGet("wx-none", "sig", "t", "n", "echo");

        assertEquals("未找到对应appid=[wx-none]的配置，请核实！", result);
    }

    @Test
    void getShouldReturnEchostrWhenSignatureValid() {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        when(mpService.checkSignature("t", "n", "sig")).thenReturn(true);

        assertEquals("echo", rest.wxmpPortalAppidGet("wx-app-1", "sig", "t", "n", "echo"));
    }

    @Test
    void getShouldRejectWhenSignatureInvalid() {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        when(mpService.checkSignature("t", "n", "sig")).thenReturn(false);

        assertEquals("非法请求", rest.wxmpPortalAppidGet("wx-app-1", "sig", "t", "n", "echo"));
    }

    // ---------- POST 消息 ----------

    @Test
    void postShouldReturnHintWhenAppIdNotConfigured() {
        when(wxMpConfiguration.getMpService("wx-none")).thenReturn(null);

        String result = rest.wxmpPortalAppidPost("wx-none", PLAIN_XML, "n", "openid-1",
            "sig", "t", null, null);

        assertEquals("未找到对应appid=[wx-none]的配置，请核实！", result);
    }

    @Test
    void postShouldRejectForgedRequest() {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        when(mpService.checkSignature("t", "n", "sig")).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
            () -> rest.wxmpPortalAppidPost("wx-app-1", PLAIN_XML, "n", "openid-1", "sig", "t", null, null));
    }

    @Test
    void postShouldReturnEmptyWhenPlainRouteNull() {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        when(mpService.checkSignature(any(), any(), any())).thenReturn(true);
        when(wxMpConfiguration.messageRouter("wx-app-1")).thenReturn(messageRouter);
        when(messageRouter.route(any())).thenReturn(null);

        String result = rest.wxmpPortalAppidPost("wx-app-1", PLAIN_XML, "n", "openid-1",
            "sig", "t", null, null);

        assertEquals("", result);
    }

    @Test
    void postShouldReturnXmlWhenPlainRouteReply() {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        when(mpService.checkSignature(any(), any(), any())).thenReturn(true);
        when(wxMpConfiguration.messageRouter("wx-app-1")).thenReturn(messageRouter);
        when(messageRouter.route(any())).thenReturn(WxMpXmlOutMessage.TEXT().content("reply").build());

        String result = rest.wxmpPortalAppidPost("wx-app-1", PLAIN_XML, "n", "openid-1",
            "sig", "t", null, null);

        assertTrue(result.contains("reply"));
    }

    @Test
    void postShouldReturnEmptyWhenRouteThrows() {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        when(mpService.checkSignature(any(), any(), any())).thenReturn(true);
        when(wxMpConfiguration.messageRouter("wx-app-1")).thenReturn(messageRouter);
        when(messageRouter.route(any())).thenThrow(new RuntimeException("route error"));

        String result = rest.wxmpPortalAppidPost("wx-app-1", PLAIN_XML, "n", "openid-1",
            "sig", "t", null, null);

        assertEquals("", result);
    }

    @Test
    void postShouldReturnEncryptedXmlForAesMessage() {
        WxMpDefaultConfigImpl configStorage = new WxMpDefaultConfigImpl();
        configStorage.setAppId("wx-aes-1");
        configStorage.setToken(TOKEN);
        configStorage.setAesKey(AES_KEY);
        WxCryptUtil.EncryptContext ctx = new WxMpCryptUtil(configStorage).encryptContext(PLAIN_XML);
        String encryptedEnvelope = "<xml>\n<Encrypt><![CDATA[" + ctx.getEncrypt() + "]]></Encrypt>\n"
            + "<MsgSignature><![CDATA[" + ctx.getSignature() + "]]></MsgSignature>\n"
            + "<TimeStamp>" + ctx.getTimeStamp() + "</TimeStamp>\n"
            + "<Nonce><![CDATA[" + ctx.getNonce() + "]]></Nonce>\n</xml>";

        when(wxMpConfiguration.getMpService("wx-aes-1")).thenReturn(mpService);
        when(mpService.checkSignature(any(), any(), any())).thenReturn(true);
        when(mpService.getWxMpConfigStorage()).thenReturn(configStorage);
        when(wxMpConfiguration.messageRouter("wx-aes-1")).thenReturn(messageRouter);
        when(messageRouter.route(any())).thenReturn(WxMpXmlOutMessage.TEXT().content("aes reply").build());

        String result = rest.wxmpPortalAppidPost("wx-aes-1", encryptedEnvelope, ctx.getNonce(), "openid-1",
            "sig", ctx.getTimeStamp(), "aes", ctx.getSignature());

        assertTrue(result.contains("<Encrypt>"));
    }

    @Test
    void postShouldReturnEmptyWhenAesRouteNull() {
        WxMpDefaultConfigImpl configStorage = new WxMpDefaultConfigImpl();
        configStorage.setAppId("wx-aes-2");
        configStorage.setToken(TOKEN);
        configStorage.setAesKey(AES_KEY);
        WxCryptUtil.EncryptContext ctx = new WxMpCryptUtil(configStorage).encryptContext(PLAIN_XML);
        String encryptedEnvelope = "<xml>\n<Encrypt><![CDATA[" + ctx.getEncrypt() + "]]></Encrypt>\n"
            + "<MsgSignature><![CDATA[" + ctx.getSignature() + "]]></MsgSignature>\n"
            + "<TimeStamp>" + ctx.getTimeStamp() + "</TimeStamp>\n"
            + "<Nonce><![CDATA[" + ctx.getNonce() + "]]></Nonce>\n</xml>";

        when(wxMpConfiguration.getMpService("wx-aes-2")).thenReturn(mpService);
        when(mpService.checkSignature(any(), any(), any())).thenReturn(true);
        when(mpService.getWxMpConfigStorage()).thenReturn(configStorage);
        when(wxMpConfiguration.messageRouter("wx-aes-2")).thenReturn(messageRouter);
        when(messageRouter.route(any())).thenReturn(null);

        String result = rest.wxmpPortalAppidPost("wx-aes-2", encryptedEnvelope, ctx.getNonce(), "openid-1",
            "sig", ctx.getTimeStamp(), "AES", ctx.getSignature());

        assertEquals("", result);
    }

    @Test
    void postShouldReturnNullForUnknownEncryptType() {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        when(mpService.checkSignature(any(), any(), any())).thenReturn(true);

        String result = rest.wxmpPortalAppidPost("wx-app-1", PLAIN_XML, "n", "openid-1",
            "sig", "t", "rsa", null);

        assertNull(result);
    }

}
