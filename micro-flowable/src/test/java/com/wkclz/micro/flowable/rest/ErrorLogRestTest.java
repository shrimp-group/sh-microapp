package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.flowable.bean.entity.FlowableApply;
import com.wkclz.micro.flowable.bean.entity.FlowableErrorLog;
import com.wkclz.micro.flowable.bean.req.ErrorHandleReq;
import com.wkclz.micro.flowable.bean.req.ErrorPageReq;
import com.wkclz.micro.flowable.bean.resp.ErrorLogResp;
import com.wkclz.micro.flowable.service.FlowableApplyService;
import com.wkclz.micro.flowable.service.FlowableErrorLogService;
import com.wkclz.web.bean.IdReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 异常监控 REST 单元测试（mock Service）
 * 覆盖：分页（业务信息回填/无关联申请跳过）、详情（缺失抛错）、标记处理（乐观锁）
 */
@ExtendWith(MockitoExtension.class)
class ErrorLogRestTest {

    @Mock
    private FlowableErrorLogService errorLogService;
    @Mock
    private FlowableApplyService applyService;

    @InjectMocks
    private ErrorLogRest rest;

    private IdReq idReq(Long id) {
        IdReq req = new IdReq();
        req.setId(id);
        return req;
    }

    private FlowableApply apply() {
        FlowableApply apply = new FlowableApply();
        apply.setBusinessType("LEAVE");
        apply.setBusinessSummary("请假");
        apply.setDesignCode("flow_1");
        return apply;
    }

    @Test
    void pageShouldFillBusinessInfoFromApply() {
        FlowableErrorLog log = new FlowableErrorLog();
        log.setApplyId(5L);
        when(errorLogService.getErrorLogPage(any(FlowableErrorLog.class))).thenReturn(PageData.of(List.of(log), 1L));
        when(applyService.selectById(5L)).thenReturn(apply());

        R<PageData<ErrorLogResp>> result = rest.page(new ErrorPageReq());

        ErrorLogResp row = result.getData().getRecords().get(0);
        assertEquals("LEAVE", row.getBusinessType());
        assertEquals("请假", row.getBusinessSummary());
        assertEquals("flow_1", row.getDesignCode());
    }

    @Test
    void pageShouldSkipWhenApplyIdMissingOrApplyNotFound() {
        FlowableErrorLog noApplyId = new FlowableErrorLog();
        FlowableErrorLog applyMissing = new FlowableErrorLog();
        applyMissing.setApplyId(9L);
        when(errorLogService.getErrorLogPage(any(FlowableErrorLog.class)))
                .thenReturn(PageData.of(List.of(noApplyId, applyMissing), 2L));
        when(applyService.selectById(9L)).thenReturn(null);

        R<PageData<ErrorLogResp>> result = rest.page(new ErrorPageReq());

        assertEquals(2, result.getData().getRecords().size());
        // 两行均未回填业务信息
        assertEquals(null, result.getData().getRecords().get(0).getBusinessType());
        assertEquals(null, result.getData().getRecords().get(1).getBusinessType());
    }

    @Test
    void infoShouldThrowWhenMissing() {
        when(errorLogService.selectById(9L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> rest.info(idReq(9L)));
    }

    @Test
    void infoShouldConvertWhenFound() {
        FlowableErrorLog log = new FlowableErrorLog();
        log.setErrorMessage("引擎异常");
        when(errorLogService.selectById(1L)).thenReturn(log);

        assertEquals("引擎异常", rest.info(idReq(1L)).getData().getErrorMessage());
    }

    @Test
    void handleShouldThrowWhenMissing() {
        when(errorLogService.selectById(9L)).thenReturn(null);
        ErrorHandleReq req = new ErrorHandleReq();
        req.setId(9L);

        assertThrows(ValidationException.class, () -> rest.handle(req));
    }

    @Test
    void handleShouldUpdateWithOptimisticLock() {
        FlowableErrorLog log = new FlowableErrorLog();
        log.setVersion(3);
        when(errorLogService.selectById(1L)).thenReturn(log);
        when(errorLogService.updateByIdSelective(any(FlowableErrorLog.class))).thenReturn(1);
        ErrorHandleReq req = new ErrorHandleReq();
        req.setId(1L);
        req.setHandleStatus("RESOLVED");
        req.setRemark("已修复");

        assertEquals(1, rest.handle(req).getData());
        verify(errorLogService).updateByIdSelective(argThat(u ->
                "RESOLVED".equals(u.getHandleStatus())
                        && "已修复".equals(u.getRemark())
                        && Integer.valueOf(3).equals(u.getVersion())));
    }
}
