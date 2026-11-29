package com.wkclz.micro.msg.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.msg.bean.dto.MsgNotificationDto;
import com.wkclz.micro.msg.bean.entity.MsgNotification;
import com.wkclz.micro.msg.bean.entity.MsgUserRecord;
import com.wkclz.micro.msg.bean.req.MsgNotificationInfoReq;
import com.wkclz.micro.msg.bean.req.MsgNotificationPageReq;
import com.wkclz.micro.msg.bean.req.MsgNotificationRecordPageReq;
import com.wkclz.micro.msg.bean.req.MsgNotificationSentReq;
import com.wkclz.micro.msg.bean.resp.MsgNotificationPageResp;
import com.wkclz.micro.msg.bean.resp.MsgNotificationRecordPageResp;
import com.wkclz.micro.msg.bean.resp.MsgNotificationResp;
import com.wkclz.micro.msg.service.MsgNotificationService;
import com.wkclz.micro.msg.service.MsgUserRecordService;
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
 * 消息通知管理端 REST 单元测试（mockStatic 登录态 + mock Service）
 * 覆盖：通知分页、发布（未指定用户报错/正常）、详情（不存在/正常）、阅读记录分页
 */
@ExtendWith(MockitoExtension.class)
class ManagerNotificationRestTest {

    @Mock
    private MsgUserRecordService msgUserRecordService;
    @Mock
    private MsgNotificationService msgNotificationService;

    @InjectMocks
    private ManagerNotificationRest rest;

    private MockedStatic<IdentityContext> identity;

    @AfterEach
    void closeIdentity() {
        if (identity != null) {
            identity.close();
        }
        IdentityContext.clear();
    }

    @Test
    void managerNotificationPageShouldConvertPageData() {
        MsgNotificationPageReq req = new MsgNotificationPageReq();
        req.setCurrent(1L);
        req.setSize(10L);
        req.setTitle("title");
        MsgNotificationDto dto = new MsgNotificationDto();
        dto.setNoticeNo("N1");
        when(msgNotificationService.getNotificationPage(any(MsgNotificationDto.class)))
                .thenReturn(PageData.of(List.of(dto), 1L, 1L, 10L));

        R<PageData<MsgNotificationPageResp>> result = rest.managerNotificationPage(req);

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("N1", result.getData().getRecords().get(0).getNoticeNo());
        ArgumentCaptor<MsgNotificationDto> captor = ArgumentCaptor.forClass(MsgNotificationDto.class);
        verify(msgNotificationService).getNotificationPage(captor.capture());
        assertEquals("title", captor.getValue().getTitle());
    }

    @Test
    void managerNotificationSentShouldReturnErrorWhenNoTargetUser() {
        MsgNotificationSentReq req = new MsgNotificationSentReq();
        req.setTitle("title");
        req.setContent("content");

        R<Integer> result = rest.managerNotificationSent(req);

        assertNull(result.getData());
        verify(msgNotificationService, org.mockito.Mockito.never()).createNotification(any());
    }

    @Test
    void managerNotificationSentShouldBuildDtoWithLoginUser() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("ADMIN");
        MsgNotificationSentReq req = new MsgNotificationSentReq();
        req.setTitle("title");
        req.setContent("content");
        req.setExtUrl("https://example.com");
        req.setSentToUser("U1");
        when(msgNotificationService.createNotification(any(MsgNotificationDto.class))).thenReturn(1);

        R<Integer> result = rest.managerNotificationSent(req);

        assertEquals(1, result.getData());
        ArgumentCaptor<MsgNotificationDto> captor = ArgumentCaptor.forClass(MsgNotificationDto.class);
        verify(msgNotificationService).createNotification(captor.capture());
        assertEquals("ADMIN", captor.getValue().getUserCode());
        assertEquals("title", captor.getValue().getTitle());
        assertEquals("content", captor.getValue().getContent());
        assertEquals("https://example.com", captor.getValue().getExtUrl());
        assertEquals("U1", captor.getValue().getSentToUser());
    }

    @Test
    void managerNotificationInfoShouldReturnErrorWhenNotFound() {
        MsgNotificationInfoReq req = new MsgNotificationInfoReq();
        req.setId(9L);
        when(msgNotificationService.selectById(9L)).thenReturn(null);

        R<MsgNotificationResp> result = rest.managerNotificationInfo(req);

        assertNull(result.getData());
    }

    @Test
    void managerNotificationInfoShouldReturnRespWhenFound() {
        MsgNotificationInfoReq req = new MsgNotificationInfoReq();
        req.setId(1L);
        MsgNotification entity = new MsgNotification();
        entity.setNoticeNo("N1");
        entity.setTitle("title");
        when(msgNotificationService.selectById(1L)).thenReturn(entity);

        R<MsgNotificationResp> result = rest.managerNotificationInfo(req);

        assertEquals("N1", result.getData().getNoticeNo());
        assertEquals("title", result.getData().getTitle());
    }

    @Test
    void managerNotificationRecordPageShouldConvertPageData() {
        MsgNotificationRecordPageReq req = new MsgNotificationRecordPageReq();
        req.setCurrent(1L);
        req.setSize(10L);
        req.setUserCode("U1");
        MsgUserRecord record = new MsgUserRecord();
        record.setNoticeNo("N1");
        when(msgUserRecordService.selectPage(any(MsgUserRecord.class)))
                .thenReturn(PageData.of(List.of(record), 1L, 1L, 10L));

        R<PageData<MsgNotificationRecordPageResp>> result = rest.managerNotificationRecordPage(req);

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("N1", result.getData().getRecords().get(0).getNoticeNo());
        ArgumentCaptor<MsgUserRecord> captor = ArgumentCaptor.forClass(MsgUserRecord.class);
        verify(msgUserRecordService).selectPage(captor.capture());
        assertEquals("U1", captor.getValue().getUserCode());
    }

}
