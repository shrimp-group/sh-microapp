package com.wkclz.micro.msg.api;

import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.msg.bean.dto.MsgNotificationDto;
import com.wkclz.micro.msg.service.MsgNotificationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 消息发送 API 单元测试（mockStatic 登录态 + mock Service）
 * 覆盖：4 个 sentMsg 重载最终均落到 4 参重载并组装 MsgNotificationDto
 */
@ExtendWith(MockitoExtension.class)
class MsgApiTest {

    @Mock
    private MsgNotificationService msgNotificationService;

    @InjectMocks
    private MsgApi msgApi;

    private MockedStatic<IdentityContext> identity;

    @AfterEach
    void closeIdentity() {
        if (identity != null) {
            identity.close();
        }
        IdentityContext.clear();
    }

    @Test
    void sentMsgWithTitleContentAndUserCode() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("ADMIN");
        when(msgNotificationService.createNotification(any(MsgNotificationDto.class))).thenReturn(1);

        Integer result = msgApi.sentMsg("title", "content", "U1");

        assertEquals(1, result);
        assertCapturedDto("title", "content", null, List.of("U1"));
    }

    @Test
    void sentMsgWithTitleContentAndUserCodes() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("ADMIN");
        when(msgNotificationService.createNotification(any(MsgNotificationDto.class))).thenReturn(1);

        Integer result = msgApi.sentMsg("title", "content", List.of("U1", "U2"));

        assertEquals(1, result);
        assertCapturedDto("title", "content", null, List.of("U1", "U2"));
    }

    @Test
    void sentMsgWithTitleContentExtUrlAndUserCode() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("ADMIN");
        when(msgNotificationService.createNotification(any(MsgNotificationDto.class))).thenReturn(1);

        Integer result = msgApi.sentMsg("title", "content", "https://example.com", "U1");

        assertEquals(1, result);
        assertCapturedDto("title", "content", "https://example.com", List.of("U1"));
    }

    @Test
    void sentMsgWithTitleContentExtUrlAndUserCodes() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("ADMIN");
        when(msgNotificationService.createNotification(any(MsgNotificationDto.class))).thenReturn(1);

        Integer result = msgApi.sentMsg("title", "content", "https://example.com", List.of("U1", "U2"));

        assertEquals(1, result);
        assertCapturedDto("title", "content", "https://example.com", List.of("U1", "U2"));
    }

    private void assertCapturedDto(String title, String content, String extUrl, List<String> sentToUsers) {
        ArgumentCaptor<MsgNotificationDto> captor = ArgumentCaptor.forClass(MsgNotificationDto.class);
        verify(msgNotificationService).createNotification(captor.capture());
        MsgNotificationDto dto = captor.getValue();
        assertEquals(title, dto.getTitle());
        assertEquals(content, dto.getContent());
        if (extUrl == null) {
            assertNull(dto.getExtUrl());
        } else {
            assertEquals(extUrl, dto.getExtUrl());
        }
        assertEquals("ADMIN", dto.getUserCode());
        assertEquals(sentToUsers, dto.getSentToUsers());
    }

}
