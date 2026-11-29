package com.wkclz.micro.wxmp.builder;

import me.chanjar.weixin.mp.bean.message.WxMpXmlMessage;
import me.chanjar.weixin.mp.bean.message.WxMpXmlOutMessage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 被动回复消息构造器单元测试：文本/图片回复的收发方与内容组装
 */
class BuilderTest {

    private WxMpXmlMessage message() {
        WxMpXmlMessage message = new WxMpXmlMessage();
        message.setFromUser("openid-1");
        message.setToUser("gh-1");
        return message;
    }

    @Test
    void textBuilderShouldAssembleReplyWithReversedUsers() {
        WxMpXmlOutMessage out = new TextBuilder().build("hello", message(), null);

        String xml = out.toXml();
        assertTrue(xml.contains("hello"));
        assertTrue(xml.contains("gh-1"));
        assertTrue(xml.contains("openid-1"));
    }

    @Test
    void imageBuilderShouldUseContentAsMediaId() {
        WxMpXmlOutMessage out = new ImageBuilder().build("media-id-1", message(), null);

        assertEquals("media-id-1", ((me.chanjar.weixin.mp.bean.message.WxMpXmlOutImageMessage) out).getMediaId());
    }

}
