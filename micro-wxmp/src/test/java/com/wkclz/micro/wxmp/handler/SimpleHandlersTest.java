package com.wkclz.micro.wxmp.handler;

import com.wkclz.micro.wxmp.service.WxmpUserService;
import me.chanjar.weixin.common.session.WxSessionManager;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.message.WxMpXmlMessage;
import me.chanjar.weixin.mp.bean.message.WxMpXmlOutMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

/**
 * 简单处理器批量单元测试：KfSession/Null/Scan/StoreCheckNotify/Location/Unsubscribe
 */
@ExtendWith(MockitoExtension.class)
class SimpleHandlersTest {

    @Mock
    private WxMpService wxMpService;
    @Mock
    private WxSessionManager sessionManager;
    @Mock
    private WxmpUserService wxmpUserService;

    private final Map<String, Object> context = Map.of();

    @Test
    void kfSessionHandlerShouldReturnNull() {
        assertNull(new KfSessionHandler().handle(new WxMpXmlMessage(), context, wxMpService, sessionManager));
    }

    @Test
    void nullHandlerShouldReturnNull() {
        assertNull(new NullHandler().handle(new WxMpXmlMessage(), context, wxMpService, sessionManager));
    }

    @Test
    void scanHandlerShouldReturnNull() throws Exception {
        assertNull(new ScanHandler().handle(new WxMpXmlMessage(), context, wxMpService, sessionManager));
    }

    @Test
    void storeCheckNotifyHandlerShouldReturnNull() {
        assertNull(new StoreCheckNotifyHandler().handle(new WxMpXmlMessage(), context, wxMpService, sessionManager));
    }

    @Test
    void unsubscribeHandlerShouldUnsubscribeUser() {
        UnsubscribeHandler handler = new UnsubscribeHandler();
        org.springframework.test.util.ReflectionTestUtils.setField(handler, "wxmpUserService", wxmpUserService);
        WxMpXmlMessage message = new WxMpXmlMessage();
        message.setFromUser("openid-unsub");

        assertNull(handler.handle(message, context, wxMpService, sessionManager));

        verify(wxmpUserService).userUnSbscribe("openid-unsub");
    }

    @Test
    void locationHandlerShouldReplyTextForLocationMessage() {
        WxMpXmlMessage message = new WxMpXmlMessage();
        message.setMsgType("location");
        message.setFromUser("openid-loc");
        message.setToUser("gh-1");

        WxMpXmlOutMessage out = new LocationHandler().handle(message, context, wxMpService, sessionManager);

        assertNotNull(out);
        assertTrue(out.toXml().contains("地理位置"));
    }

    @Test
    void locationHandlerShouldSwallowBuildExceptionForLocationMessage() {
        // getToUser 抛出运行时异常，构造文本回复失败进入异常分支
        WxMpXmlMessage message = new WxMpXmlMessage() {
            @Override
            public String getToUser() {
                throw new IllegalStateException("build fail");
            }
        };
        message.setMsgType("location");
        message.setFromUser("openid-loc");

        assertNull(new LocationHandler().handle(message, context, wxMpService, sessionManager));
    }

    @Test
    void locationHandlerShouldLogForLocationEvent() {
        WxMpXmlMessage message = new WxMpXmlMessage();
        message.setMsgType("event");
        message.setLatitude(22.5);
        message.setLongitude(114.0);
        message.setPrecision(10.0);

        assertNull(new LocationHandler().handle(message, context, wxMpService, sessionManager));
    }

}
