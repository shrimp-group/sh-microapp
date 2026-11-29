package com.wkclz.micro.wxmp.handler;

import com.wkclz.micro.wxmp.handler.spi.MenuSpi;
import me.chanjar.weixin.common.session.WxSessionManager;
import me.chanjar.weixin.common.api.WxConsts;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.message.WxMpXmlMessage;
import me.chanjar.weixin.mp.bean.message.WxMpXmlOutMessage;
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
import static org.mockito.Mockito.when;

/**
 * 菜单点击处理器单元测试
 * 覆盖：VIEW 事件短路、无 SPI、SPI 正常返回、SPI 执行异常
 */
@ExtendWith(MockitoExtension.class)
class MenuHandlerTest {

    @Mock
    private MenuSpi menuSpi;
    @Mock
    private WxMpService weixinService;
    @Mock
    private WxSessionManager sessionManager;

    private MenuHandler handler;

    private final Map<String, Object> context = Map.of();

    @BeforeEach
    void setUp() {
        handler = new MenuHandler();
    }

    @Test
    void handleShouldReturnNullForViewEvent() {
        WxMpXmlMessage message = new WxMpXmlMessage();
        message.setEvent(WxConsts.EventType.VIEW);

        assertNull(handler.handle(message, context, weixinService, sessionManager));
    }

    @Test
    void handleShouldReturnNullWhenSpiAbsent() {
        WxMpXmlMessage message = new WxMpXmlMessage();
        message.setEvent(WxConsts.EventType.CLICK);

        assertNull(handler.handle(message, context, weixinService, sessionManager));
    }

    @Test
    void handleShouldReturnSpiResult() {
        ReflectionTestUtils.setField(handler, "menuSpi", menuSpi);
        WxMpXmlMessage message = new WxMpXmlMessage();
        message.setEvent(WxConsts.EventType.CLICK);
        WxMpXmlOutMessage out = WxMpXmlOutMessage.TEXT().content("menu reply").build();
        when(menuSpi.autoReply(message, context, weixinService, sessionManager)).thenReturn(out);

        assertSame(out, handler.handle(message, context, weixinService, sessionManager));
    }

    @Test
    void handleShouldReturnNullWhenSpiThrows() {
        ReflectionTestUtils.setField(handler, "menuSpi", menuSpi);
        when(menuSpi.autoReply(any(), any(), any(), any())).thenThrow(new RuntimeException("spi error"));

        assertNull(handler.handle(new WxMpXmlMessage(), context, weixinService, sessionManager));
    }

}
