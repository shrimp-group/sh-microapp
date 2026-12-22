package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.flowable.client.bean.req.ProcInsIdsReq;
import com.wkclz.flowable.client.bean.req.TaskCompleteReq;
import com.wkclz.flowable.client.bean.req.TaskIdReq;
import com.wkclz.flowable.client.bean.req.TaskPageReq;
import com.wkclz.flowable.client.bean.resp.InstanceActiveTaskResp;
import com.wkclz.flowable.client.bean.resp.TaskPageResp;
import com.wkclz.flowable.client.bean.resp.TaskResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.flowable.client.flowable.ProcessDeployClient;
import com.wkclz.flowable.client.flowable.ProcessDefinitionClient;
import com.wkclz.flowable.client.flowable.ProcessInstanceClient;
import com.wkclz.flowable.client.flowable.TaskClient;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.entity.FlowableApply;
import com.wkclz.micro.flowable.bean.entity.FlowableApproval;
import com.wkclz.micro.flowable.bean.enums.ApprovalAction;
import com.wkclz.micro.flowable.bean.enums.ApplyStatus;
import com.wkclz.micro.flowable.bean.req.ApprovalListReq;
import com.wkclz.micro.flowable.bean.req.TaskDelegateReq;
import com.wkclz.micro.flowable.bean.req.TaskRejectReq;
import com.wkclz.micro.flowable.bean.req.TaskTransferReq;
import com.wkclz.micro.flowable.bean.req.TaskUrgeReq;
import com.wkclz.micro.flowable.bean.resp.ApprovalResp;
import com.wkclz.micro.flowable.bean.resp.ApplyPageResp;
import com.wkclz.micro.flowable.service.FlowableApplyService;
import com.wkclz.micro.flowable.service.FlowableApprovalService;
import com.wkclz.micro.flowable.service.FlowableCallbackService;
import com.wkclz.micro.flowable.service.FlowableCcService;
import com.wkclz.micro.flowable.service.FlowableNodeConfigService;
import com.wkclz.micro.flowable.service.FlowableNotifyService;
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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 任务审批 REST 单元测试（mockStatic 登录态 + mock Service/Client）
 * 覆盖：待办/已办分页业务回填、详情回填、通过（流程结束状态更新）/认领/取消认领/
 * 驳回/转办/委派、审批意见时间线、审批意见落库异常吞并、任务详情查询失败降级
 */
@ExtendWith(MockitoExtension.class)
class FlowableTaskRestTest {

    @Mock
    private ProcessDeployClient deployClient;
    @Mock
    private ProcessDefinitionClient definitionClient;
    @Mock
    private ProcessInstanceClient instanceClient;
    @Mock
    private TaskClient taskClient;

    @Mock
    private FlowableApprovalService approvalService;
    @Mock
    private FlowableApplyService applyService;
    @Mock
    private FlowableNodeConfigService nodeConfigService;
    @Mock
    private FlowableCcService ccService;
    @Mock
    private FlowableCallbackService callbackService;
    @Mock
    private FlowableNotifyService notifyService;

    @InjectMocks
    private FlowableTaskRest rest;

    private MockedStatic<IdentityContext> identity;

    @BeforeEach
    void setUp() {
        FlowableClient client = new FlowableClient(deployClient, definitionClient, instanceClient, taskClient, null);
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

    private TaskPageResp taskPageResp(String procInsId) {
        TaskPageResp resp = new TaskPageResp();
        resp.setProcessInstanceId(procInsId);
        resp.setTaskDefinitionKey("task_1");
        resp.setAssignee("U9");
        return resp;
    }

    private ApplyPageResp applyPageResp(String procInsId) {
        ApplyPageResp resp = new ApplyPageResp();
        resp.setProcInsId(procInsId);
        resp.setDesignCode("flow_1");
        resp.setBusinessType("LEAVE");
        resp.setBusinessSummary("请假");
        resp.setDesignName("请假流程");
        resp.setApplyCode("apply_1");
        resp.setStartUserId("U001");
        return resp;
    }

    private TaskResp taskResp() {
        TaskResp resp = new TaskResp();
        resp.setTaskId("T1");
        resp.setTaskName("部门审批");
        resp.setTaskDefinitionKey("task_1");
        resp.setProcessInstanceId("PI1");
        return resp;
    }

    private void stubTaskInfo(TaskResp resp) {
        org.mockito.Mockito.doReturn(R.ok(resp)).when(taskClient).info(any(TaskIdReq.class));
    }

    @Test
    void todoPageShouldPassThroughWhenDataNull() {
        openIdentity();
        // 引擎返回 data 为空时不做回填
        org.mockito.Mockito.doReturn(R.ok(null)).when(taskClient).todoPage(any(TaskPageReq.class));

        R<PageData<TaskPageResp>> result = rest.todoPage(new TaskPageReq());

        assertEquals(null, result.getData());
        verify(applyService, never()).selectByProcInsIdsWithProcess(anyCollection());
    }

    @Test
    void todoPageShouldFilterByCurrentUserAndIgnoreExternalAssignee() {
        openIdentity();
        org.mockito.Mockito.doReturn(R.ok(null)).when(taskClient).todoPage(any(TaskPageReq.class));
        TaskPageReq req = new TaskPageReq();
        req.setAssignee("U_OTHER");

        rest.todoPage(req);

        // 待办固定按当前用户过滤，外部 assignee 传参被覆盖
        verify(taskClient).todoPage(org.mockito.ArgumentMatchers.argThat(r -> "U001".equals(r.getAssignee())));
    }

    @Test
    void todoPageShouldFillBusinessInfo() {
        openIdentity();
        PageData<TaskPageResp> page = PageData.of(List.of(taskPageResp("PI1")), 1L);
        org.mockito.Mockito.doReturn(R.ok(page)).when(taskClient).todoPage(any(TaskPageReq.class));
        when(applyService.selectByProcInsIdsWithProcess(anyCollection())).thenReturn(List.of(applyPageResp("PI1")));
        when(nodeConfigService.groupByProcessCode(any())).thenReturn(Map.of());
        when(nodeConfigService.calcAssigneeText(any(), any(), any(), any())).thenReturn("U9");

        R<PageData<TaskPageResp>> result = rest.todoPage(new TaskPageReq());

        TaskPageResp row = result.getData().getRecords().get(0);
        assertEquals("LEAVE", row.getBusinessType());
        assertEquals("请假流程", row.getDefinitionName());
        assertEquals("apply_1", row.getBusinessKey());
        assertEquals("U9", row.getAssigneeText());
    }

    @Test
    void todoPageShouldSkipRowWhenApplyMissing() {
        openIdentity();
        PageData<TaskPageResp> page = PageData.of(List.of(taskPageResp("PI1"), taskPageResp("PI2")), 2L);
        org.mockito.Mockito.doReturn(R.ok(page)).when(taskClient).todoPage(any(TaskPageReq.class));
        when(applyService.selectByProcInsIdsWithProcess(anyCollection())).thenReturn(List.of());

        R<PageData<TaskPageResp>> result = rest.todoPage(new TaskPageReq());

        assertNull(result.getData().getRecords().get(0).getBusinessType());
    }

    @Test
    void donePageShouldFilterByCurrentUserAndFill() {
        openIdentity();
        PageData<TaskPageResp> page = PageData.of(List.of(taskPageResp("PI1")), 1L);
        org.mockito.Mockito.doReturn(R.ok(page)).when(taskClient).donePage(any(TaskPageReq.class));
        when(applyService.selectByProcInsIdsWithProcess(anyCollection())).thenReturn(List.of(applyPageResp("PI1")));
        when(nodeConfigService.groupByProcessCode(any())).thenReturn(Map.of());
        when(nodeConfigService.calcAssigneeText(any(), any(), any(), any()))
                .thenReturn(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER);

        R<PageData<TaskPageResp>> result = rest.donePage(new TaskPageReq());

        // 已办固定按当前用户过滤
        verify(taskClient).donePage(org.mockito.ArgumentMatchers.argThat(req -> "U001".equals(req.getAssignee())));
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER, result.getData().getRecords().get(0).getAssigneeText());
    }

    @Test
    void taskInfoShouldPassThroughWhenRespMissing() {
        stubTaskInfo(null);

        R<TaskResp> result = rest.taskInfo(new TaskIdReq());

        assertNull(result.getData());
    }

    @Test
    void taskInfoShouldPassThroughWhenProcInsIdMissing() {
        TaskResp resp = taskResp();
        resp.setProcessInstanceId(null);
        stubTaskInfo(resp);

        R<TaskResp> result = rest.taskInfo(new TaskIdReq());

        assertNull(result.getData().getDefinitionKey());
    }

    @Test
    void taskInfoShouldFillDefinitionAndBusinessKey() {
        stubTaskInfo(taskResp());
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(applyPageResp("PI1"));

        R<TaskResp> result = rest.taskInfo(new TaskIdReq());

        assertEquals("flow_1", result.getData().getDefinitionKey());
        assertEquals("请假流程", result.getData().getDefinitionName());
        assertEquals("apply_1", result.getData().getBusinessKey());
    }

    @Test
    void completeShouldRecordApprovalAndKeepStatusWhenActive() {
        openIdentity();
        TaskResp task = taskResp();
        stubTaskInfo(task);
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient).complete(any(TaskCompleteReq.class));
        InstanceActiveTaskResp assembly = new InstanceActiveTaskResp();
        assembly.setProcessInstanceId("PI1");
        org.mockito.Mockito.doReturn(R.ok(List.of(assembly)))
                .when(taskClient).activeTaskList(any(ProcInsIdsReq.class));
        TaskCompleteReq req = new TaskCompleteReq();
        req.setTaskId("T1");
        req.setComment("同意");

        R<Integer> result = rest.complete(req);

        assertEquals(1, result.getData());
        verify(approvalService).insert(org.mockito.ArgumentMatchers.argThat(approval ->
                ApprovalAction.APPROVE.name().equals(approval.getAction())
                        && "同意".equals(approval.getComment())
                        && "U001".equals(approval.getApproverId())));
        // 流程仍有活动任务，不更新申请单状态
        verify(applyService, never()).updateStatusByProcInsId(any(), any());
        // 通过成功后触发抄送检测与新待办提醒
        verify(ccService).detectAndRecord("PI1");
        verify(notifyService).detectAndNotify("PI1");
        // 流程未结束：仅触发节点流转回调，不触发流程结束回调
        verify(callbackService).onNodeTransition(null, task, ApprovalAction.APPROVE);
        verify(callbackService, never()).onProcessEnd(any(), any());
    }

    @Test
    void completeShouldUpdateApplyStatusWhenProcessEnded() {
        openIdentity();
        TaskResp task = taskResp();
        stubTaskInfo(task);
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient).complete(any(TaskCompleteReq.class));
        org.mockito.Mockito.doReturn(R.ok(List.of())).when(taskClient).activeTaskList(any(ProcInsIdsReq.class));
        FlowableApply apply = new FlowableApply();
        apply.setId(7L);
        when(applyService.updateStatusByProcInsId("PI1", ApplyStatus.APPROVED.name())).thenReturn(apply);
        TaskCompleteReq req = new TaskCompleteReq();
        req.setTaskId("T1");

        R<Integer> result = rest.complete(req);

        assertEquals(1, result.getData());
        verify(applyService).updateStatusByProcInsId("PI1", ApplyStatus.APPROVED.name());
        // 流程结束：触发流程结束回调（以更新前申请单组装上下文）与节点流转回调
        verify(callbackService).onProcessEnd(apply, ApplyStatus.APPROVED);
        verify(callbackService).onNodeTransition(null, task, ApprovalAction.APPROVE);
    }

    @Test
    void claimShouldRecordApproval() {
        openIdentity();
        stubTaskInfo(taskResp());
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient).claim(any(TaskIdReq.class));
        when(applyService.selectByProcInsId("PI1")).thenReturn(new FlowableApply());

        R<Integer> result = rest.claim(taskIdReq());

        assertEquals(1, result.getData());
        verify(approvalService).insert(org.mockito.ArgumentMatchers.argThat(approval ->
                ApprovalAction.CLAIM.name().equals(approval.getAction())));
    }

    @Test
    void unclaimShouldPassThrough() {
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient).unclaim(any(TaskIdReq.class));

        assertEquals(1, rest.unclaim(taskIdReq()).getData());
        verify(approvalService, never()).insert(any(FlowableApproval.class));
    }

    @Test
    void approvalListShouldFilterByProcInsIdAndApplyId() {
        when(approvalService.selectByEntity(any(FlowableApproval.class))).thenReturn(List.of(new FlowableApproval()));
        ApprovalListReq req = new ApprovalListReq();
        req.setProcInsId("PI1");
        req.setApplyId(5L);

        R<List<ApprovalResp>> result = rest.approvalList(req);

        assertEquals(1, result.getData().size());
        verify(approvalService).selectByEntity(org.mockito.ArgumentMatchers.argThat(param ->
                "PI1".equals(param.getProcInsId()) && Long.valueOf(5L).equals(param.getApplyId())));
    }

    @Test
    void rejectShouldRecordApproval() {
        openIdentity();
        TaskResp task = taskResp();
        stubTaskInfo(task);
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient).reject(any(com.wkclz.flowable.client.bean.req.TaskRejectReq.class));
        TaskRejectReq req = new TaskRejectReq();
        req.setTaskId("T1");
        req.setComment("材料不全");
        req.setTargetNodeKey("task_0");

        assertEquals(1, rest.reject(req).getData());
        verify(approvalService).insert(org.mockito.ArgumentMatchers.argThat(approval ->
                ApprovalAction.REJECT.name().equals(approval.getAction())));
        // 驳回成功后触发抄送检测与新待办提醒
        verify(ccService).detectAndRecord("PI1");
        verify(notifyService).detectAndNotify("PI1");
        // 驳回成功后触发节点流转回调（REJECT）
        verify(callbackService).onNodeTransition(null, task, ApprovalAction.REJECT);
    }

    @Test
    void transferShouldRecordApprovalWithTargetUser() {
        openIdentity();
        stubTaskInfo(taskResp());
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient).transfer(any(com.wkclz.flowable.client.bean.req.TaskTransferReq.class));
        TaskTransferReq req = new TaskTransferReq();
        req.setTaskId("T1");
        req.setTargetUserId("U8");

        assertEquals(1, rest.transfer(req).getData());
        verify(approvalService).insert(org.mockito.ArgumentMatchers.argThat(approval ->
                ApprovalAction.TRANSFER.name().equals(approval.getAction())
                        && "U8".equals(approval.getTargetUserId())));
    }

    @Test
    void delegateShouldRecordApprovalWithTargetUser() {
        openIdentity();
        stubTaskInfo(taskResp());
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient).delegate(any(com.wkclz.flowable.client.bean.req.TaskDelegateReq.class));
        TaskDelegateReq req = new TaskDelegateReq();
        req.setTaskId("T1");
        req.setTargetUserId("U8");

        assertEquals(1, rest.delegate(req).getData());
        verify(approvalService).insert(org.mockito.ArgumentMatchers.argThat(approval ->
                ApprovalAction.DELEGATE.name().equals(approval.getAction())));
    }

    @Test
    void addSignShouldRecordApprovalWithJoinedUsers() {
        openIdentity();
        stubTaskInfo(taskResp());
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient)
                .addSign(any(com.wkclz.flowable.client.bean.req.TaskAddSignReq.class));
        com.wkclz.micro.flowable.bean.req.TaskAddSignReq req = new com.wkclz.micro.flowable.bean.req.TaskAddSignReq();
        req.setTaskId("T1");
        req.setSignType("BEFORE");
        req.setUserIds(List.of("U2", "U3"));
        req.setComment("加签");

        assertEquals(1, rest.addSign(req).getData());
        // 透传 client 字段一一拷贝，审批意见 targetUserId 为逗号拼接值
        verify(taskClient).addSign(org.mockito.ArgumentMatchers.argThat(clientReq ->
                "T1".equals(clientReq.getTaskId()) && "BEFORE".equals(clientReq.getSignType())
                        && List.of("U2", "U3").equals(clientReq.getUserIds()) && "加签".equals(clientReq.getComment())));
        verify(approvalService).insert(org.mockito.ArgumentMatchers.argThat(approval ->
                ApprovalAction.ADD_SIGN.name().equals(approval.getAction())
                        && "U2,U3".equals(approval.getTargetUserId())));
    }

    @Test
    void removeSignShouldRecordApprovalWithJoinedUsers() {
        openIdentity();
        stubTaskInfo(taskResp());
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient)
                .removeSign(any(com.wkclz.flowable.client.bean.req.TaskRemoveSignReq.class));
        com.wkclz.micro.flowable.bean.req.TaskRemoveSignReq req = new com.wkclz.micro.flowable.bean.req.TaskRemoveSignReq();
        req.setTaskId("T1");
        req.setUserIds(List.of("U2", "U3"));
        req.setComment("减签");

        assertEquals(1, rest.removeSign(req).getData());
        verify(taskClient).removeSign(org.mockito.ArgumentMatchers.argThat(clientReq ->
                "T1".equals(clientReq.getTaskId())
                        && List.of("U2", "U3").equals(clientReq.getUserIds()) && "减签".equals(clientReq.getComment())));
        verify(approvalService).insert(org.mockito.ArgumentMatchers.argThat(approval ->
                ApprovalAction.REMOVE_SIGN.name().equals(approval.getAction())
                        && "U2,U3".equals(approval.getTargetUserId())));
    }

    @Test
    void recordApprovalShouldSwallowInsertFailure() {
        openIdentity();
        stubTaskInfo(taskResp());
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient).claim(any(TaskIdReq.class));
        doThrow(new IllegalStateException("db down")).when(approvalService).insert(any(FlowableApproval.class));

        // 审批意见落库失败不影响主流程返回
        assertEquals(1, rest.claim(taskIdReq()).getData());
        verify(approvalService).insert(any(FlowableApproval.class));
    }

    @Test
    void completeShouldContinueWhenTaskInfoFailed() {
        openIdentity();
        // 任务详情查询失败降级：不阻断主流程
        org.mockito.Mockito.doThrow(new IllegalStateException("engine down")).when(taskClient).info(any(TaskIdReq.class));
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient).complete(any(TaskCompleteReq.class));
        TaskCompleteReq req = new TaskCompleteReq();
        req.setTaskId("T1");

        assertEquals(1, rest.complete(req).getData());
        // task 为 null：updateApplyStatusIfEnded 直接短路，不查活动任务
        verify(taskClient, never()).activeTaskList(any(ProcInsIdsReq.class));
        // task 为 null：仍触发节点流转回调，nodeKey/nodeName 为 null
        verify(callbackService).onNodeTransition(null, null, ApprovalAction.APPROVE);
    }

    @Test
    void completeShouldSwallowActiveTaskCheckFailure() {
        openIdentity();
        TaskResp task = taskResp();
        stubTaskInfo(task);
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient).complete(any(TaskCompleteReq.class));
        org.mockito.Mockito.doThrow(new IllegalStateException("engine down"))
                .when(taskClient).activeTaskList(any(ProcInsIdsReq.class));
        TaskCompleteReq req = new TaskCompleteReq();
        req.setTaskId("T1");

        assertEquals(1, rest.complete(req).getData());
        verify(applyService, never()).updateStatusByProcInsId(any(), any());
        // 活动任务检查失败：不触发流程结束回调，节点流转回调仍触发
        verify(callbackService, never()).onProcessEnd(any(), any());
        verify(callbackService).onNodeTransition(null, task, ApprovalAction.APPROVE);
    }

    @Test
    void taskInfoShouldContinueWhenTaskInfoFailedInRecordApproval() {
        openIdentity();
        // 任务详情查询异常时 task 为 null，审批意见仍落库（procInsId 兜底空串）
        org.mockito.Mockito.doThrow(new IllegalStateException("engine down")).when(taskClient).info(any(TaskIdReq.class));
        org.mockito.Mockito.doReturn(R.ok(1)).when(taskClient).claim(any(TaskIdReq.class));

        assertEquals(1, rest.claim(taskIdReq()).getData());
        verify(approvalService).insert(org.mockito.ArgumentMatchers.argThat(approval ->
                "".equals(approval.getProcInsId())));
    }

    @Test
    void urgeShouldDelegateToNotifyService() {
        TaskUrgeReq req = new TaskUrgeReq();
        req.setProcInsId("PI1");
        when(notifyService.urge(req)).thenReturn(2);

        R<Integer> result = rest.urge(req);

        assertEquals(2, result.getData());
        verify(notifyService).urge(req);
    }

    private TaskIdReq taskIdReq() {
        TaskIdReq req = new TaskIdReq();
        req.setTaskId("T1");
        return req;
    }
}
