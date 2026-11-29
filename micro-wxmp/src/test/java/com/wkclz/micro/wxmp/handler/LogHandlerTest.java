package com.wkclz.micro.wxmp.handler;

import com.wkclz.micro.wxmp.handler.spi.LogSpi;
import me.chanjar.weixin.common.session.WxSessionManager;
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
 * 日志处理器单元测试
 * 覆盖：无 SPI、SPI 正常返回、SPI 执行异常
 */
@ExtendWith(MockitoExtension.class)
class LogHandlerTest {

    @Mock
    private LogSpi logSpi;
    @Mock
    private WxMpService wxMpService;
    @Mock
    private WxSessionManager sessionManager;

    private LogHandler handler;

    @BeforeEach
    void setUp() {
        handler = new LogHandler();
    }

    private final Map<String, Object> context = Map.of();

    @Test
    void handleShouldReturnNullWhenSpiAbsent() {
        assertNull(handler.handle(new WxMpXmlMessage(), context, wxMpService, sessionManager));
    }

    @Test
    void handleShouldReturnSpiResult() {
        ReflectionTestUtils.setField(handler, "logSpi", logSpi);
        WxMpXmlMessage message = new WxMpXmlMessage();
        WxMpXmlOutMessage out = WxMpXmlOutMessage.TEXT().content("ok").build();
        when(logSpi.autoReply(message, context, wxMpService, sessionManager)).thenReturn(out);

        assertSame(out, handler.handle(message, context, wxMpService, sessionManager));
    }

    @Test
    void handleShouldSwallowSpiException() {
        ReflectionTestUtils.setField(handler, "logSpi", logSpi);
        when(logSpi.autoReply(any(), any(), any(), any())).thenThrow(new RuntimeException("spi error"));

        assertNull(handler.handle(new WxMpXmlMessage(), context, wxMpService, sessionManager));
    }

}
