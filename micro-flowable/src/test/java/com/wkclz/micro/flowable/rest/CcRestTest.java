package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.flowable.bean.entity.FlowableCcRecord;
import com.wkclz.micro.flowable.bean.req.CcReadReq;
import com.wkclz.micro.flowable.bean.req.CcRecordPageReq;
import com.wkclz.micro.flowable.bean.resp.CcRecordPageResp;
import com.wkclz.micro.flowable.service.FlowableCcRecordService;
import com.wkclz.web.bean.IdReq;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 我的抄送 REST 单元测试（mockStatic 登录态 + mock Service）
 * 覆盖：分页强制当前用户（外部 ccUser 不可注入）、readFlag/keyword 筛选转发、
 * 详情读取即标记已读（service 固定收当前用户防越权）、存在/不存在分支、
 * 已读标记 id/ids 二选一校验与委托、更新行数返回
 */
@ExtendWith(MockitoExtension.class)
class CcRestTest {

    @Mock
    private FlowableCcRecordService ccRecordService;

    @InjectMocks
    private CcRest rest;

    private MockedStatic<IdentityContext> identity;

    @BeforeEach
    void setUp() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("U001");
    }

    @AfterEach
    void closeIdentity() {
        identity.close();
    }

    @Test
    void pageShouldForceCurrentUser() {
        when(ccRecordService.getMyCcPage(any(FlowableCcRecord.class), any()))
                .thenReturn(PageData.of(List.of(new CcRecordPageResp()), 1L));

        R<PageData<CcRecordPageResp>> result = rest.page(new CcRecordPageReq());

        assertEquals(1, result.getData().getRecords().size());
        // 查询实体固定按当前登录用户过滤
        verify(ccRecordService).getMyCcPage(argThat(query -> query != null && "U001".equals(query.getCcUser())), any());
    }

    @Test
    void pageShouldForwardReadFlagAndKeyword() {
        when(ccRecordService.getMyCcPage(any(FlowableCcRecord.class), any()))
                .thenReturn(PageData.of(List.of(), 0L));
        CcRecordPageReq req = new CcRecordPageReq();
        req.setReadFlag(0);
        req.setKeyword("请假");

        rest.page(req);

        verify(ccRecordService).getMyCcPage(argThat(query ->
                query != null && Integer.valueOf(0).equals(query.getReadFlag()) && "U001".equals(query.getCcUser())), eq("请假"));
    }

    @Test
    void infoShouldForceCurrentUserAgainstUnauthorizedAccess() {
        // 详情查询固定按当前登录用户过滤（对齐 page/read 防越权约定），id 为唯一外部入参
        when(ccRecordService.ccInfo(any(), any())).thenReturn(new CcRecordPageResp());

        IdReq req = new IdReq();
        req.setId(5L);
        rest.info(req);

        // service 收到的 ccUser 必须为当前用户而非外部传参
        verify(ccRecordService).ccInfo(eq(5L), eq("U001"));
    }

    @Test
    void infoShouldReturnRespAndTriggerMarkReadWhenPresent() {
        CcRecordPageResp info = new CcRecordPageResp();
        info.setProcInsId("PI1");
        info.setProcessName("请假流程");
        when(ccRecordService.ccInfo(5L, "U001")).thenReturn(info);

        IdReq req = new IdReq();
        req.setId(5L);
        R<CcRecordPageResp> result = rest.info(req);

        assertEquals("PI1", result.getData().getProcInsId());
        assertEquals("请假流程", result.getData().getProcessName());
        // 读取即标记已读（查询与标记同在 service.ccInfo 内完成）
        verify(ccRecordService).ccInfo(eq(5L), eq("U001"));
    }

    @Test
    void infoShouldReturnErrorWhenNotFound() {
        when(ccRecordService.ccInfo(404L, "U001")).thenReturn(null);

        IdReq req = new IdReq();
        req.setId(404L);
        R<CcRecordPageResp> result = rest.info(req);

        assertEquals("id is error", result.getMsg());
    }

    @Test
    void readShouldMarkSingleId() {
        when(ccRecordService.markRead(anyList(), eq("U001"), any(LocalDateTime.class))).thenReturn(1);
        CcReadReq req = new CcReadReq();
        req.setId(5L);

        R<Integer> result = rest.read(req);

        assertEquals(1, result.getData());
        verify(ccRecordService).markRead(eq(List.of(5L)), eq("U001"), any(LocalDateTime.class));
    }

    @Test
    void readShouldMarkBatchIds() {
        when(ccRecordService.markRead(anyList(), eq("U001"), any(LocalDateTime.class))).thenReturn(2);
        CcReadReq req = new CcReadReq();
        req.setIds(List.of(1L, 2L));

        R<Integer> result = rest.read(req);

        assertEquals(2, result.getData());
        verify(ccRecordService).markRead(eq(List.of(1L, 2L)), eq("U001"), any(LocalDateTime.class));
    }

    @Test
    void readShouldThrowWhenIdAndIdsBothMissing() {
        assertThrows(ValidationException.class, () -> rest.read(new CcReadReq()));

        CcReadReq emptyIds = new CcReadReq();
        emptyIds.setIds(List.of());
        assertThrows(ValidationException.class, () -> rest.read(emptyIds));
    }

    @Test
    void readShouldPreferSingleIdWhenBothPresent() {
        when(ccRecordService.markRead(anyList(), eq("U001"), any(LocalDateTime.class))).thenReturn(1);
        CcReadReq req = new CcReadReq();
        req.setId(5L);
        req.setIds(List.of(1L, 2L));

        rest.read(req);

        // id 优先于 ids
        ArgumentCaptor<List<Long>> captor = ArgumentCaptor.forClass(List.class);
        verify(ccRecordService).markRead(captor.capture(), eq("U001"), any(LocalDateTime.class));
        assertEquals(List.of(5L), captor.getValue());
    }
}
