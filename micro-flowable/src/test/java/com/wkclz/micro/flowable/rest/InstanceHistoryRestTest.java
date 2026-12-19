package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.flowable.client.bean.req.HistoryPageReq;
import com.wkclz.flowable.client.bean.req.InstanceIdReq;
import com.wkclz.flowable.client.bean.resp.HistoryActivityResp;
import com.wkclz.flowable.client.bean.resp.HistoryInstancePageResp;
import com.wkclz.flowable.client.bean.resp.HistoryTaskPageResp;
import com.wkclz.flowable.client.bean.resp.ProcessInstancePageResp;
import com.wkclz.flowable.client.bean.resp.ProcessInstanceResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.flowable.client.flowable.HistoryClient;
import com.wkclz.flowable.client.flowable.ProcessDeployClient;
import com.wkclz.flowable.client.flowable.ProcessDefinitionClient;
import com.wkclz.flowable.client.flowable.ProcessInstanceClient;
import com.wkclz.micro.flowable.bean.entity.FlowableApply;
import com.wkclz.micro.flowable.bean.entity.FlowableApproval;
import com.wkclz.micro.flowable.bean.enums.ApplyStatus;
import com.wkclz.micro.flowable.bean.req.InstanceWithdrawReq;
import com.wkclz.micro.flowable.service.FlowableApplyService;
import com.wkclz.micro.flowable.service.FlowableApprovalService;
import com.wkclz.micro.flowable.service.FlowableCallbackService;
import com.wkclz.core.identity.IdentityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 实例/历史 REST 单元测试（mockStatic 登录态 + mock Service/Client）
 * 覆盖：实例/历史分页业务信息回填（命中/未命中）、详情与历史透传、撤回（状态更新+意见补写+落库失败吞并）
 */
@ExtendWith(MockitoExtension.class)
class InstanceHistoryRestTest {

    @Mock
    private ProcessDeployClient deployClient;
    @Mock
    private ProcessDefinitionClient definitionClient;
    @Mock
    private ProcessInstanceClient instanceClient;
    @Mock
    private HistoryClient historyClient;

    @Mock
    private FlowableApplyService applyService;
    @Mock
    private FlowableApprovalService approvalService;
    @Mock
    private FlowableCallbackService callbackService;

    @InjectMocks
    private InstanceHistoryRest rest;

    private MockedStatic<IdentityContext> identity;

    @BeforeEach
    void setUp() {
        FlowableClient client = new FlowableClient(deployClient, definitionClient, instanceClient, null, historyClient);
        ReflectionTestUtils.setField(rest, "flowableClient", client);
    }

    private void openIdentity() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("U001");
    }

    @AfterEach
    void closeIdentity() {
        if (identity != null) {
            identity.close();
        }
    }

    private FlowableApply apply(String applyCode) {
        FlowableApply apply = new FlowableApply();
        apply.setApplyCode(applyCode);
        apply.setBusinessType("LEAVE");
        apply.setBusinessSummary("请假");
        return apply;
    }

    @Test
    void instancePageShouldPassThroughWhenDataNull() {
        // 引擎返回 data 为空时不做回填
        org.mockito.Mockito.doReturn(R.ok(null))
                .when(instanceClient).page(any(com.wkclz.flowable.client.bean.req.ProcessInstancePageReq.class));

        R<PageData<ProcessInstancePageResp>> result = rest.instancePage(new com.wkclz.flowable.client.bean.req.ProcessInstancePageReq());

        assertEquals(null, result.getData());
        verify(applyService, never()).selectByApplyCodes(anyCollection());
    }

    @Test
    void instancePageShouldFillBusinessInfo() {
        ProcessInstancePageResp row = new ProcessInstancePageResp();
        row.setBusinessKey("apply_1");
        org.mockito.Mockito.doReturn(R.ok(PageData.of(List.of(row), 1L)))
                .when(instanceClient).page(any(com.wkclz.flowable.client.bean.req.ProcessInstancePageReq.class));
        when(applyService.selectByApplyCodes(anyCollection())).thenReturn(List.of(apply("apply_1")));

        R<PageData<ProcessInstancePageResp>> result = rest.instancePage(new com.wkclz.flowable.client.bean.req.ProcessInstancePageReq());

        assertEquals("LEAVE", result.getData().getRecords().get(0).getBusinessType());
    }

    @Test
    void instancePageShouldSkipUnknownApplyCode() {
        ProcessInstancePageResp row = new ProcessInstancePageResp();
        row.setBusinessKey("apply_x");
        org.mockito.Mockito.doReturn(R.ok(PageData.of(List.of(row), 1L)))
                .when(instanceClient).page(any(com.wkclz.flowable.client.bean.req.ProcessInstancePageReq.class));
        when(applyService.selectByApplyCodes(anyCollection())).thenReturn(List.of());

        R<PageData<ProcessInstancePageResp>> result = rest.instancePage(new com.wkclz.flowable.client.bean.req.ProcessInstancePageReq());

        // 未命中申请单的行不回填
        assertEquals(null, result.getData().getRecords().get(0).getBusinessType());
    }

    @Test
    void instanceInfoShouldPassThrough() {
        ProcessInstanceResp instanceResp = new ProcessInstanceResp();
        org.mockito.Mockito.doReturn(R.ok(instanceResp)).when(instanceClient).info(any(com.wkclz.web.bean.IdReq.class));

        assertSame(instanceResp, rest.instanceInfo(new com.wkclz.web.bean.IdReq()).getData());
    }

    @Test
    void historyInstancePageShouldFillBusinessInfo() {
        HistoryInstancePageResp row = new HistoryInstancePageResp();
        row.setBusinessKey("apply_1");
        org.mockito.Mockito.doReturn(R.ok(PageData.of(List.of(row), 1L)))
                .when(historyClient).instancePage(any(HistoryPageReq.class));
        when(applyService.selectByApplyCodes(anyCollection())).thenReturn(List.of(apply("apply_1")));

        R<PageData<HistoryInstancePageResp>> result = rest.historyInstancePage(new HistoryPageReq());

        assertEquals("LEAVE", result.getData().getRecords().get(0).getBusinessType());
    }

    @Test
    void historyTaskPageShouldPassThrough() {
        org.mockito.Mockito.doReturn(R.ok(PageData.of(List.<HistoryTaskPageResp>of(), 0L)))
                .when(historyClient).taskPage(any(HistoryPageReq.class));

        R<PageData<HistoryTaskPageResp>> result = rest.historyTaskPage(new HistoryPageReq());

        assertEquals(0, result.getData().getRecords().size());
    }

    @Test
    void historyActivityListShouldPassThrough() {
        org.mockito.Mockito.doReturn(R.ok(List.<HistoryActivityResp>of()))
                .when(historyClient).activityList(any(InstanceIdReq.class));

        assertEquals(0, rest.historyActivityList(new InstanceIdReq()).getData().size());
    }

    @Test
    void withdrawShouldUpdateStatusAndRecordApproval() {
        openIdentity();
        org.mockito.Mockito.doReturn(R.ok(1))
                .when(instanceClient).withdraw(any(com.wkclz.flowable.client.bean.req.InstanceWithdrawReq.class));
        FlowableApply apply = apply("apply_1");
        apply.setId(5L);
        when(applyService.updateStatusByProcInsId("PI1", "WITHDRAWN")).thenReturn(apply);
        InstanceWithdrawReq req = new InstanceWithdrawReq();
        req.setProcInsId("PI1");
        req.setComment("不申请了");

        R<Integer> result = rest.withdraw(req);

        assertEquals(1, result.getData());
        verify(approvalService).insert(org.mockito.ArgumentMatchers.argThat(approval ->
                "PI1".equals(approval.getProcInsId())
                        && Long.valueOf(5L).equals(approval.getApplyId())
                        && "不申请了".equals(approval.getComment())));
        // 撤回状态同步成功后触发流程结束回调（WITHDRAWN）
        verify(callbackService).onProcessEnd(apply, ApplyStatus.WITHDRAWN);
    }

    @Test
    void withdrawShouldRecordApprovalWithoutApplyWhenMissing() {
        openIdentity();
        org.mockito.Mockito.doReturn(R.ok(1))
                .when(instanceClient).withdraw(any(com.wkclz.flowable.client.bean.req.InstanceWithdrawReq.class));
        when(applyService.updateStatusByProcInsId("PI1", "WITHDRAWN")).thenReturn(null);
        InstanceWithdrawReq req = new InstanceWithdrawReq();
        req.setProcInsId("PI1");

        R<Integer> result = rest.withdraw(req);

        assertEquals(1, result.getData());
        verify(approvalService).insert(org.mockito.ArgumentMatchers.argThat(approval ->
                "PI1".equals(approval.getProcInsId()) && approval.getApplyId() == null));
        // 申请单未找到：回调以 null 申请单触发，由回调服务内部跳过
        verify(callbackService).onProcessEnd(null, ApplyStatus.WITHDRAWN);
    }

    @Test
    void withdrawShouldSwallowApprovalFailure() {
        openIdentity();
        org.mockito.Mockito.doReturn(R.ok(1))
                .when(instanceClient).withdraw(any(com.wkclz.flowable.client.bean.req.InstanceWithdrawReq.class));
        when(applyService.updateStatusByProcInsId("PI1", "WITHDRAWN")).thenReturn(null);
        doThrow(new IllegalStateException("db down")).when(approvalService).insert(any(FlowableApproval.class));
        InstanceWithdrawReq req = new InstanceWithdrawReq();
        req.setProcInsId("PI1");

        // 意见落库失败不影响撤回返回
        assertEquals(1, rest.withdraw(req).getData());
    }
}
