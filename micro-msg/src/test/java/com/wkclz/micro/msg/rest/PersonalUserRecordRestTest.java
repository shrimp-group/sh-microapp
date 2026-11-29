package com.wkclz.micro.msg.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.msg.bean.dto.MsgUserRecordDto;
import com.wkclz.micro.msg.bean.entity.MsgUserRecord;
import com.wkclz.micro.msg.bean.req.MsgUserRecordInfoReq;
import com.wkclz.micro.msg.bean.req.MsgUserRecordListReq;
import com.wkclz.micro.msg.bean.req.MsgUserRecordPageReq;
import com.wkclz.micro.msg.bean.req.MsgUserRecordReadedReq;
import com.wkclz.micro.msg.bean.resp.MsgUserRecordPageResp;
import com.wkclz.micro.msg.bean.resp.MsgUserRecordResp;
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
 * 个人消息记录 REST 单元测试（mockStatic 登录态 + mock Service）
 * 覆盖：个人列表（默认/自定义 size）、分页、详情阅读、批量已读（空参报错/正常）
 */
@ExtendWith(MockitoExtension.class)
class PersonalUserRecordRestTest {

    @Mock
    private MsgUserRecordService msgUserRecordService;

    @InjectMocks
    private PersonalUserRecordRest rest;

    private MockedStatic<IdentityContext> identity;

    private void openIdentity() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("U001");
    }

    @AfterEach
    void closeIdentity() {
        if (identity != null) {
            identity.close();
        }
        IdentityContext.clear();
    }

    @Test
    void personalMsgListShouldDefaultSizeTo100() {
        openIdentity();
        MsgUserRecordListReq req = new MsgUserRecordListReq();
        req.setNoticeNo("N1");
        MsgUserRecordDto record = new MsgUserRecordDto();
        record.setNoticeNo("N1");
        record.setTitle("title");
        when(msgUserRecordService.getPersonalRecordList(any(MsgUserRecordDto.class))).thenReturn(List.of(record));

        R<List<MsgUserRecordResp>> result = rest.personalMsgList(req);

        assertEquals(1, result.getData().size());
        assertEquals("title", result.getData().get(0).getTitle());
        ArgumentCaptor<MsgUserRecordDto> captor = ArgumentCaptor.forClass(MsgUserRecordDto.class);
        verify(msgUserRecordService).getPersonalRecordList(captor.capture());
        assertEquals("U001", captor.getValue().getUserCode());
        assertEquals(100L, captor.getValue().getSize());
        assertEquals("N1", captor.getValue().getNoticeNo());
    }

    @Test
    void personalMsgListShouldKeepCustomSize() {
        openIdentity();
        MsgUserRecordListReq req = new MsgUserRecordListReq();
        req.setSize(5L);
        when(msgUserRecordService.getPersonalRecordList(any(MsgUserRecordDto.class))).thenReturn(List.of());

        R<List<MsgUserRecordResp>> result = rest.personalMsgList(req);

        assertEquals(0, result.getData().size());
        ArgumentCaptor<MsgUserRecordDto> captor = ArgumentCaptor.forClass(MsgUserRecordDto.class);
        verify(msgUserRecordService).getPersonalRecordList(captor.capture());
        assertEquals(5L, captor.getValue().getSize());
    }

    @Test
    void personalMsgPageShouldConvertPageData() {
        openIdentity();
        MsgUserRecordPageReq req = new MsgUserRecordPageReq();
        req.setCurrent(1L);
        req.setSize(10L);
        MsgUserRecordDto record = new MsgUserRecordDto();
        record.setNoticeNo("N1");
        when(msgUserRecordService.getPersonalRecordPage(any(MsgUserRecordDto.class)))
                .thenReturn(PageData.of(List.of(record), 1L, 1L, 10L));

        R<PageData<MsgUserRecordPageResp>> result = rest.personalMsgPage(req);

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("N1", result.getData().getRecords().get(0).getNoticeNo());
        ArgumentCaptor<MsgUserRecordDto> captor = ArgumentCaptor.forClass(MsgUserRecordDto.class);
        verify(msgUserRecordService).getPersonalRecordPage(captor.capture());
        assertEquals("U001", captor.getValue().getUserCode());
    }

    @Test
    void personalMsgInfoShouldReturnRespWhenFound() {
        MsgUserRecordInfoReq req = new MsgUserRecordInfoReq();
        req.setId(5L);
        MsgUserRecordDto info = new MsgUserRecordDto();
        info.setNoticeNo("N1");
        info.setTitle("title");
        when(msgUserRecordService.getNoticeById(5L)).thenReturn(info);

        R<MsgUserRecordResp> result = rest.personalMsgInfo(req);

        assertEquals("N1", result.getData().getNoticeNo());
        assertEquals("title", result.getData().getTitle());
    }

    @Test
    void personalMsgInfoShouldReturnRespWhenNull() {
        MsgUserRecordInfoReq req = new MsgUserRecordInfoReq();
        req.setId(404L);
        when(msgUserRecordService.getNoticeById(404L)).thenReturn(null);

        R<MsgUserRecordResp> result = rest.personalMsgInfo(req);

        assertNull(result.getData());
    }

    @Test
    void personalMsgReadedShouldReturnErrorWhenNoIds() {
        MsgUserRecordReadedReq req = new MsgUserRecordReadedReq();

        R<Integer> result = rest.personalMsgReaded(req);

        assertNull(result.getData());
        verify(msgUserRecordService, org.mockito.Mockito.never()).userMarkRecodeReaded(any());
    }

    @Test
    void personalMsgReadedShouldDelegateWithIdAndIds() {
        MsgUserRecordReadedReq req = new MsgUserRecordReadedReq();
        req.setId(1L);
        req.setIds(List.of(2L, 3L));
        when(msgUserRecordService.userMarkRecodeReaded(any(MsgUserRecord.class))).thenReturn(3);

        R<Integer> result = rest.personalMsgReaded(req);

        assertEquals(3, result.getData());
        ArgumentCaptor<MsgUserRecord> captor = ArgumentCaptor.forClass(MsgUserRecord.class);
        verify(msgUserRecordService).userMarkRecodeReaded(captor.capture());
        assertEquals(1L, captor.getValue().getId());
        assertEquals(List.of(2L, 3L), captor.getValue().getIds());
    }

}
