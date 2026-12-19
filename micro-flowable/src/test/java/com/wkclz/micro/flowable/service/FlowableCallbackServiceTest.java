package com.wkclz.micro.flowable.service;

import com.wkclz.micro.flowable.bean.dto.FlowableNodeTransitionContext;
import com.wkclz.micro.flowable.bean.dto.FlowableProcessEndContext;
import com.wkclz.micro.flowable.bean.entity.FlowableApply;
import com.wkclz.micro.flowable.bean.entity.FlowableErrorLog;
import com.wkclz.micro.flowable.bean.enums.ApprovalAction;
import com.wkclz.micro.flowable.bean.enums.ApplyStatus;
import com.wkclz.micro.flowable.bean.enums.ErrorType;
import com.wkclz.micro.flowable.bean.enums.HandleStatus;
import com.wkclz.micro.flowable.spi.FlowableCallbackSpi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 业务回调服务单元测试（mock ObjectProvider + ErrorLogService）
 * 覆盖：申请单为 null 跳过、SPI 未注册 no-op、单/多实现回调、SPI 异常降级落 CALLBACK_ERROR 日志且不向上抛、
 * 落库失败吞并、task 为 null 时节点字段为 null
 */
@ExtendWith(MockitoExtension.class)
class FlowableCallbackServiceTest {

    @Mock
    private ObjectProvider<FlowableCallbackSpi> spiProvider;
    @Mock
    private FlowableErrorLogService errorLogService;
    @Mock
    private FlowableCallbackSpi spiA;
    @Mock
    private FlowableCallbackSpi spiB;

    @InjectMocks
    private FlowableCallbackService service;

    private FlowableApply apply() {
        FlowableApply apply = new FlowableApply();
        apply.setId(7L);
        apply.setApplyCode("apply_1");
        apply.setProcInsId("PI1");
        apply.setDesignCode("flow_1");
        apply.setBusinessType("LEAVE");
        apply.setBusinessSummary("请假");
        apply.setBusinessData("{\"days\":1}");
        apply.setStartUserId("U001");
        return apply;
    }

    @Test
    void onProcessEndShouldSkipWhenApplyNull() {
        service.onProcessEnd(null, ApplyStatus.APPROVED);

        // 申请单为 null：不遍历 SPI、不落日志
        verify(spiProvider, never()).stream();
        verify(errorLogService, never()).insert(any(FlowableErrorLog.class));
    }

    @Test
    void onProcessEndShouldNoOpWhenSpiMissing() {
        when(spiProvider.stream()).thenReturn(Stream.empty());

        service.onProcessEnd(apply(), ApplyStatus.APPROVED);

        // SPI 未注册：静默跳过，无异常、无错误日志
        verify(errorLogService, never()).insert(any(FlowableErrorLog.class));
    }

    @Test
    void onProcessEndShouldDeliverContextToSpi() {
        when(spiProvider.stream()).thenReturn(Stream.of(spiA));

        service.onProcessEnd(apply(), ApplyStatus.APPROVED);

        ArgumentCaptor<FlowableProcessEndContext> captor = ArgumentCaptor.forClass(FlowableProcessEndContext.class);
        verify(spiA).onProcessEnd(captor.capture());
        FlowableProcessEndContext context = captor.getValue();
        assertEquals(7L, context.getApplyId());
        assertEquals("apply_1", context.getApplyCode());
        assertEquals("PI1", context.getProcInsId());
        assertEquals("flow_1", context.getDesignCode());
        assertEquals("LEAVE", context.getBusinessType());
        assertEquals("请假", context.getBusinessSummary());
        assertEquals("{\"days\":1}", context.getBusinessData());
        assertEquals("U001", context.getStartUserId());
        assertEquals(ApplyStatus.APPROVED.name(), context.getStatus());
        verify(spiA, never()).onNodeTransition(any(FlowableNodeTransitionContext.class));
    }

    @Test
    void onProcessEndShouldContinueNextSpiWhenFirstFails() {
        when(spiProvider.stream()).thenReturn(Stream.of(spiA, spiB));
        doThrow(new IllegalStateException("biz down")).when(spiA).onProcessEnd(any(FlowableProcessEndContext.class));

        // 首个 SPI 抛异常不向上抛，后续 SPI 仍被调用
        service.onProcessEnd(apply(), ApplyStatus.APPROVED);

        verify(spiB).onProcessEnd(any(FlowableProcessEndContext.class));
        ArgumentCaptor<FlowableErrorLog> captor = ArgumentCaptor.forClass(FlowableErrorLog.class);
        verify(errorLogService).insert(captor.capture());
        FlowableErrorLog errorLog = captor.getValue();
        assertEquals(ErrorType.CALLBACK_ERROR.name(), errorLog.getErrorType());
        assertEquals("PI1", errorLog.getProcInsId());
        assertEquals(7L, errorLog.getApplyId());
        assertTrue(errorLog.getClientMethod().startsWith("FlowableCallbackSpi"));
        assertEquals(HandleStatus.PENDING.name(), errorLog.getHandleStatus());
        assertNotNull(errorLog.getOccurTime());
        assertTrue(errorLog.getRequestData().contains("\"procInsId\":\"PI1\""));
        assertTrue(errorLog.getRequestData().contains("\"status\":\"APPROVED\""));
        assertTrue(errorLog.getErrorMessage().contains("FlowableCallbackSpi") && errorLog.getErrorMessage().contains("biz down"));
        assertTrue(errorLog.getErrorStack().contains("IllegalStateException"));
    }

    @Test
    void onProcessEndShouldSwallowErrorLogSaveFailure() {
        when(spiProvider.stream()).thenReturn(Stream.of(spiA, spiB));
        doThrow(new IllegalStateException("biz down")).when(spiA).onProcessEnd(any(FlowableProcessEndContext.class));
        doThrow(new IllegalStateException("db down")).when(errorLogService).insert(any(FlowableErrorLog.class));

        // 落库失败仅 log.error，后续 SPI 仍被调用
        service.onProcessEnd(apply(), ApplyStatus.APPROVED);

        verify(spiB).onProcessEnd(any(FlowableProcessEndContext.class));
    }

    @Test
    void onNodeTransitionShouldSkipWhenApplyNull() {
        service.onNodeTransition(null, null, ApprovalAction.APPROVE);

        verify(spiProvider, never()).stream();
        verify(errorLogService, never()).insert(any(FlowableErrorLog.class));
    }

    @Test
    void onNodeTransitionShouldDeliverContextToSpi() {
        when(spiProvider.stream()).thenReturn(Stream.of(spiA));
        com.wkclz.flowable.client.bean.resp.TaskResp task = new com.wkclz.flowable.client.bean.resp.TaskResp();
        task.setTaskDefinitionKey("task_1");
        task.setTaskName("部门审批");

        service.onNodeTransition(apply(), task, ApprovalAction.APPROVE);

        ArgumentCaptor<FlowableNodeTransitionContext> captor = ArgumentCaptor.forClass(FlowableNodeTransitionContext.class);
        verify(spiA).onNodeTransition(captor.capture());
        FlowableNodeTransitionContext context = captor.getValue();
        assertEquals(7L, context.getApplyId());
        assertEquals("apply_1", context.getApplyCode());
        assertEquals("PI1", context.getProcInsId());
        assertEquals("flow_1", context.getDesignCode());
        assertEquals("LEAVE", context.getBusinessType());
        assertEquals("U001", context.getStartUserId());
        assertEquals("task_1", context.getNodeKey());
        assertEquals("部门审批", context.getNodeName());
        assertEquals(ApprovalAction.APPROVE.name(), context.getAction());
    }

    @Test
    void onNodeTransitionShouldNullNodeFieldsWhenTaskNull() {
        when(spiProvider.stream()).thenReturn(Stream.of(spiA));

        // 任务查询失败：仍触发回调，nodeKey/nodeName 为 null
        service.onNodeTransition(apply(), null, ApprovalAction.REJECT);

        ArgumentCaptor<FlowableNodeTransitionContext> captor = ArgumentCaptor.forClass(FlowableNodeTransitionContext.class);
        verify(spiA).onNodeTransition(captor.capture());
        assertNull(captor.getValue().getNodeKey());
        assertNull(captor.getValue().getNodeName());
        assertEquals(ApprovalAction.REJECT.name(), captor.getValue().getAction());
    }

    @Test
    void onNodeTransitionShouldDegradeWhenSpiFails() {
        when(spiProvider.stream()).thenReturn(Stream.of(spiA));
        doThrow(new IllegalStateException("biz down")).when(spiA).onNodeTransition(any(FlowableNodeTransitionContext.class));

        // SPI 异常降级落库，不向上抛
        service.onNodeTransition(apply(), null, ApprovalAction.REJECT);

        ArgumentCaptor<FlowableErrorLog> captor = ArgumentCaptor.forClass(FlowableErrorLog.class);
        verify(errorLogService).insert(captor.capture());
        assertEquals(ErrorType.CALLBACK_ERROR.name(), captor.getValue().getErrorType());
        assertTrue(captor.getValue().getRequestData().contains("\"action\":\"REJECT\""));
    }

    @Test
    void spiDefaultOnNodeTransitionShouldBeNoOp() {
        // 未重写 onNodeTransition 的实现走 default 空实现，可安全调用
        FlowableCallbackSpi spi = new FlowableCallbackSpi() {
            @Override
            public void onProcessEnd(FlowableProcessEndContext context) {
            }
        };
        spi.onNodeTransition(new FlowableNodeTransitionContext());
    }
}
