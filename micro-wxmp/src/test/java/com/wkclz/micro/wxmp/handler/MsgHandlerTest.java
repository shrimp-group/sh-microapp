package com.wkclz.micro.wxmp.handler;

import com.wkclz.micro.wxmp.handler.spi.MsgSpi;
import com.wkclz.micro.wxmp.service.WxmpKfMsgService;
import me.chanjar.weixin.common.session.WxSessionManager;
import me.chanjar.weixin.common.api.WxConsts;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.message.WxMpXmlMessage;
import me.chanjar.weixin.mp.bean.message.WxMpXmlOutMessage;
import me.chanjar.weixin.mp.config.WxMpConfigStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 客服消息处理器单元测试
 * 覆盖：非事件消息落库（成功/失败）、事件消息跳过落库、无 SPI 默认文本回复、SPI 正常/异常
 */
@ExtendWith(MockitoExtension.class)
class MsgHandlerTest {

    @Mock
    private MsgSpi msgSpi;
    @Mock
    private WxmpKfMsgService wxmpKfMsgService;
    @Mock
    private WxMpService weixinService;
    @Mock
    private WxMpConfigStorage configStorage;
    @Mock
    private WxSessionManager sessionManager;

    private MsgHandler handler;

    private final Map<String, Object> context = Map.of();

    @BeforeEach
    void setUp() {
        handler = new MsgHandler();
        ReflectionTestUtils.setField(handler, "wxmpKfMsgService", wxmpKfMsgService);
        when(weixinService.getWxMpConfigStorage()).thenReturn(configStorage);
        when(configStorage.getAppId()).thenReturn("wx-app-1");
    }

    private WxMpXmlMessage textMessage() {
        WxMpXmlMessage message = new WxMpXmlMessage();
        message.setMsgType("text");
        message.setMsgId(100L);
        message.setFromUser("openid-1");
        message.setToUser("gh-1");
        message.setContent("hello");
        message.setCreateTime(1767225600000L);
        return message;
    }

    @Test
    void handleShouldPersistKfMsgAndReplyDefaultTextWhenSpiAbsent() {
        WxMpXmlMessage message = textMessage();
        when(wxmpKfMsgService.insert(any())).thenReturn(1);

        WxMpXmlOutMessage out = handler.handle(message, context, weixinService, sessionManager);

        assertNotNull(out);
        assertTrue(out.toXml().contains("收到信息内容"));
        verify(wxmpKfMsgService).insert(any());
    }

    @Test
    void handleShouldContinueWhenPersistFailed() {
        WxMpXmlMessage message = textMessage();
        doThrow(new RuntimeException("db error")).when(wxmpKfMsgService).insert(any());

        WxMpXmlOutMessage out = handler.handle(message, context, weixinService, sessionManager);

        assertNotNull(out);
        assertTrue(out.toXml().contains("收到信息内容"));
    }

    @Test
    void handleShouldSkipPersistForEventMessage() {
        WxMpXmlMessage message = textMessage();
        message.setMsgType(WxConsts.XmlMsgType.EVENT);

        WxMpXmlOutMessage out = handler.handle(message, context, weixinService, sessionManager);

        assertNotNull(out);
        verify(wxmpKfMsgService, org.mockito.Mockito.never()).insert(any());
    }

    @Test
    void handleShouldReturnSpiResult() {
        ReflectionTestUtils.setField(handler, "msgSpi", msgSpi);
        WxMpXmlMessage message = textMessage();
        WxMpXmlOutMessage out = WxMpXmlOutMessage.TEXT().content("auto reply").build();
        when(msgSpi.autoReply(message, context, weixinService, sessionManager)).thenReturn(out);

        assertSame(out, handler.handle(message, context, weixinService, sessionManager));
    }

    @Test
    void handleShouldReturnNullWhenSpiThrows() {
        ReflectionTestUtils.setField(handler, "msgSpi", msgSpi);
        when(msgSpi.autoReply(any(), any(), any(), any())).thenThrow(new RuntimeException("spi error"));

        assertNull(handler.handle(textMessage(), context, weixinService, sessionManager));
    }

}
