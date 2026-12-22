package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.flowable.client.bean.req.TaskCompleteReq;
import com.wkclz.flowable.client.bean.req.TaskIdReq;
import com.wkclz.flowable.client.bean.req.TaskPageReq;
import com.wkclz.flowable.client.bean.resp.TaskPageResp;
import com.wkclz.flowable.client.bean.resp.TaskResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.micro.flowable.bean.entity.FlowableApply;
import com.wkclz.micro.flowable.bean.entity.FlowableApproval;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.enums.ApprovalAction;
import com.wkclz.micro.flowable.bean.enums.ApplyStatus;
import com.wkclz.micro.flowable.bean.req.ApprovalListReq;
import com.wkclz.micro.flowable.bean.req.TaskUrgeReq;
import com.wkclz.micro.flowable.bean.resp.ApprovalResp;
import com.wkclz.micro.flowable.bean.resp.ApplyPageResp;
import com.wkclz.micro.flowable.service.FlowableApplyService;
import com.wkclz.micro.flowable.service.FlowableApprovalService;
import com.wkclz.micro.flowable.service.FlowableCallbackService;
import com.wkclz.micro.flowable.service.FlowableCcService;
import com.wkclz.micro.flowable.service.FlowableNodeConfigService;
import com.wkclz.micro.flowable.service.FlowableNotifyService;
import com.wkclz.tool.utils.BeanUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Tag(name = "5.业务端-任务审批", description = "待办/已办/审批流转/审批意见")
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class FlowableTaskRest {


    @Resource
    private FlowableClient flowableClient;
    @Resource
    private FlowableApprovalService approvalService;
    @Resource
    private FlowableApplyService applyService;
    @Resource
    private FlowableNodeConfigService nodeConfigService;
    @Resource
    private FlowableCcService ccService;
    @Resource
    private FlowableCallbackService callbackService;
    @Resource
    private FlowableNotifyService notifyService;

    @Operation(summary = "1.任务审批-待办分页查询")
    @GetMapping(Route.TASK_TODO_PAGE)
    public R<PageData<TaskPageResp>> todoPage(@Valid TaskPageReq req) {
        // 待办固定按当前用户过滤，忽略外部 assignee 传参
        req.setAssignee(IdentityContext.getUserCode());
        R<PageData<TaskPageResp>> result = flowableClient.getTask().todoPage(req);
        fillTaskInfo(result.getData(), TaskPageResp::getProcessInstanceId, TaskPageResp::getTaskDefinitionKey,
                TaskPageResp::getAssignee,
                (r, a) -> { r.setBusinessType(a.getBusinessType()); r.setBusinessSummary(a.getBusinessSummary()); r.setDefinitionName(a.getDesignName()); r.setBusinessKey(a.getApplyCode()); },
                (r, text) -> r.setAssigneeText(text));
        return result;
    }

    @Operation(summary = "2.任务审批-已办分页查询")
    @GetMapping(Route.TASK_DONE_PAGE)
    public R<PageData<TaskPageResp>> donePage(@Valid TaskPageReq req) {
        // 已办固定按当前用户过滤
        req.setAssignee(IdentityContext.getUserCode());
        R<PageData<TaskPageResp>> result = flowableClient.getTask().donePage(req);
        fillTaskInfo(result.getData(), TaskPageResp::getProcessInstanceId, TaskPageResp::getTaskDefinitionKey,
                TaskPageResp::getAssignee,
                (r, a) -> { r.setBusinessType(a.getBusinessType()); r.setBusinessSummary(a.getBusinessSummary()); r.setDefinitionName(a.getDesignName()); r.setBusinessKey(a.getApplyCode()); },
                (r, text) -> r.setAssigneeText(text));
        return result;
    }

    @Operation(summary = "3.任务审批-详情")
    @GetMapping(Route.TASK_INFO)
    public R<TaskResp> taskInfo(@Valid TaskIdReq req) {
        R<TaskResp> result = flowableClient.getTask().info(req);
        TaskResp resp = result.getData();
        // 引擎任务不直接返回流程定义名称，按流程实例 ID JOIN 设计表回填 definitionKey / definitionName
        if (resp != null && resp.getProcessInstanceId() != null) {
            ApplyPageResp apply = applyService.selectByProcInsIdWithProcess(resp.getProcessInstanceId());
            if (apply != null) {
                resp.setDefinitionKey(apply.getDesignCode());
                resp.setDefinitionName(apply.getDesignName());
                resp.setBusinessKey(apply.getApplyCode());
            }
        }
        return result;
    }

    @Operation(summary = "4.任务审批-通过", description = "完成任务（审批通过）")
    @PostMapping(Route.TASK_COMPLETE)
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> complete(@Valid @RequestBody TaskCompleteReq req) {
        log.info("完成任务: taskId={}", req.getTaskId());
        TaskResp task = getTaskInfo(req.getTaskId());
        R<Integer> result = flowableClient.getTask().complete(req);
        recordApproval(req.getTaskId(), ApprovalAction.APPROVE, req.getComment(), null, task);
        // 若完成后流程已无活动任务，说明流程结束，更新申请单状态为已通过
        updateApplyStatusIfEnded(procInsIdOf(task), ApplyStatus.APPROVED);
        // 通过成功后检测抄送节点（内部全量降级，失败不影响审批结果）
        ccService.detectAndRecord(procInsIdOf(task));
        // 通过成功后触发节点流转回调（apply 为 null 时内部跳过；内部全量降级）
        FlowableApply apply = applyService.selectByProcInsId(procInsIdOf(task));
        callbackService.onNodeTransition(apply, task, ApprovalAction.APPROVE);
        // 通过成功后检测新待办并发送提醒（内部全量降级，失败不影响审批结果）
        notifyService.detectAndNotify(procInsIdOf(task));
        return result;
    }

    @Operation(summary = "5.任务审批-认领")
    @PostMapping(Route.TASK_CLAIM)
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> claim(@Valid @RequestBody TaskIdReq req) {
        log.info("认领任务: taskId={}", req.getTaskId());
        TaskResp task = getTaskInfo(req.getTaskId());
        R<Integer> result = flowableClient.getTask().claim(req);
        recordApproval(req.getTaskId(), ApprovalAction.CLAIM, null, null, task);
        return result;
    }

    @Operation(summary = "6.任务审批-取消认领")
    @PostMapping(Route.TASK_UNCLAIM)
    public R<Integer> unclaim(@Valid @RequestBody TaskIdReq req) {
        log.info("取消认领: taskId={}", req.getTaskId());
        return flowableClient.getTask().unclaim(req);
    }

    @Operation(summary = "7.任务审批-意见时间线")
    @GetMapping(Route.APPROVAL_LIST)
    public R<List<ApprovalResp>> approvalList(@Valid ApprovalListReq req) {
        FlowableApproval param = new FlowableApproval();
        if (req.getProcInsId() != null) { param.setProcInsId(req.getProcInsId()); }
        if (req.getApplyId() != null) { param.setApplyId(req.getApplyId()); }
        List<FlowableApproval> list = approvalService.selectByEntity(param);
        return R.ok(BeanUtil.cp(list, ApprovalResp.class));
    }

    @Operation(summary = "8.任务审批-驳回")
    @PostMapping(Route.TASK_REJECT)
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> reject(@Valid @RequestBody com.wkclz.micro.flowable.bean.req.TaskRejectReq req) {
        log.info("驳回任务: taskId={}", req.getTaskId());
        com.wkclz.flowable.client.bean.req.TaskRejectReq clientReq = new com.wkclz.flowable.client.bean.req.TaskRejectReq();
        clientReq.setTaskId(req.getTaskId());
        clientReq.setComment(req.getComment());
        clientReq.setTargetNodeKey(req.getTargetNodeKey());
        TaskResp task = getTaskInfo(req.getTaskId());
        R<Integer> result = flowableClient.getTask().reject(clientReq);
        recordApproval(req.getTaskId(), ApprovalAction.REJECT, req.getComment(), null, task);
        // 驳回成功后检测抄送节点（重走路径可能再次进入 CC，幂等去重；内部全量降级）
        ccService.detectAndRecord(procInsIdOf(task));
        // 驳回成功后触发节点流转回调（apply 为 null 时内部跳过；内部全量降级）
        FlowableApply apply = applyService.selectByProcInsId(procInsIdOf(task));
        callbackService.onNodeTransition(apply, task, ApprovalAction.REJECT);
        // 驳回成功后检测新待办并发送提醒（内部全量降级，失败不影响审批结果）
        notifyService.detectAndNotify(procInsIdOf(task));
        return result;
    }

    @Operation(summary = "9.任务审批-转办")
    @PostMapping(Route.TASK_TRANSFER)
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> transfer(@Valid @RequestBody com.wkclz.micro.flowable.bean.req.TaskTransferReq req) {
        log.info("转办任务: taskId={}, targetUserId={}", req.getTaskId(), req.getTargetUserId());
        com.wkclz.flowable.client.bean.req.TaskTransferReq clientReq = new com.wkclz.flowable.client.bean.req.TaskTransferReq();
        clientReq.setTaskId(req.getTaskId());
        clientReq.setTargetUserId(req.getTargetUserId());
        clientReq.setComment(req.getComment());
        TaskResp task = getTaskInfo(req.getTaskId());
        R<Integer> result = flowableClient.getTask().transfer(clientReq);
        recordApproval(req.getTaskId(), ApprovalAction.TRANSFER, req.getComment(), req.getTargetUserId(), task);
        // 转办成功后检测新待办并发送提醒（新受理人；内部全量降级，失败不影响审批结果）
        notifyService.detectAndNotify(procInsIdOf(task));
        return result;
    }

    @Operation(summary = "10.任务审批-委派")
    @PostMapping(Route.TASK_DELEGATE)
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> delegate(@Valid @RequestBody com.wkclz.micro.flowable.bean.req.TaskDelegateReq req) {
        log.info("委派任务: taskId={}, targetUserId={}", req.getTaskId(), req.getTargetUserId());
        com.wkclz.flowable.client.bean.req.TaskDelegateReq clientReq = new com.wkclz.flowable.client.bean.req.TaskDelegateReq();
        clientReq.setTaskId(req.getTaskId());
        clientReq.setTargetUserId(req.getTargetUserId());
        clientReq.setComment(req.getComment());
        TaskResp task = getTaskInfo(req.getTaskId());
        R<Integer> result = flowableClient.getTask().delegate(clientReq);
        recordApproval(req.getTaskId(), ApprovalAction.DELEGATE, req.getComment(), req.getTargetUserId(), task);
        // 委派成功后检测新待办并发送提醒（被委派人；内部全量降级，失败不影响审批结果）
        notifyService.detectAndNotify(procInsIdOf(task));
        return result;
    }

    @Operation(summary = "11.任务审批-加签", description = "BEFORE=被加签人先审（处理完回到原审批人）/ AFTER=被加签人后审（原审批人视为已通过，队列耗尽任务自动完成）")
    @PostMapping(Route.TASK_ADD_SIGN)
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> addSign(@Valid @RequestBody com.wkclz.micro.flowable.bean.req.TaskAddSignReq req) {
        log.info("任务加签: taskId={}, signType={}, userIds={}", req.getTaskId(), req.getSignType(), req.getUserIds());
        com.wkclz.flowable.client.bean.req.TaskAddSignReq clientReq = new com.wkclz.flowable.client.bean.req.TaskAddSignReq();
        clientReq.setTaskId(req.getTaskId());
        clientReq.setSignType(req.getSignType());
        clientReq.setUserIds(req.getUserIds());
        clientReq.setComment(req.getComment());
        TaskResp task = getTaskInfo(req.getTaskId());
        R<Integer> result = flowableClient.getTask().addSign(clientReq);
        recordApproval(req.getTaskId(), ApprovalAction.ADD_SIGN, req.getComment(), String.join(",", req.getUserIds()), task);
        // 加签成功后检测新待办并发送提醒（被加签人；内部全量降级，失败不影响审批结果）
        notifyService.detectAndNotify(procInsIdOf(task));
        return result;
    }

    @Operation(summary = "12.任务审批-减签", description = "移除已加签且未审批的人，仅加签发起人可操作")
    @PostMapping(Route.TASK_REMOVE_SIGN)
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> removeSign(@Valid @RequestBody com.wkclz.micro.flowable.bean.req.TaskRemoveSignReq req) {
        log.info("任务减签: taskId={}, userIds={}", req.getTaskId(), req.getUserIds());
        com.wkclz.flowable.client.bean.req.TaskRemoveSignReq clientReq = new com.wkclz.flowable.client.bean.req.TaskRemoveSignReq();
        clientReq.setTaskId(req.getTaskId());
        clientReq.setUserIds(req.getUserIds());
        clientReq.setComment(req.getComment());
        TaskResp task = getTaskInfo(req.getTaskId());
        R<Integer> result = flowableClient.getTask().removeSign(clientReq);
        recordApproval(req.getTaskId(), ApprovalAction.REMOVE_SIGN, req.getComment(), String.join(",", req.getUserIds()), task);
        return result;
    }

    @Operation(summary = "13.任务审批-催办", description = "发起人对运行实例当前活动任务审批人发送催办通知，同一实例同一审批人默认 30 分钟内仅一次")
    @PostMapping(Route.TASK_URGE)
    public R<Integer> urge(@Valid @RequestBody TaskUrgeReq req) {
        log.info("任务催办: procInsId={}", req.getProcInsId());
        return R.ok(notifyService.urge(req));
    }

    /**
     * 回填任务行业务信息：按流程实例 ID 批量反查申请单（JOIN 流程表），回填业务类型/摘要/流程名称，
     * 处理人展示文本按审批人类型计算（引擎受理人优先）
     */
    private <T> void fillTaskInfo(PageData<T> page, java.util.function.Function<T, String> procInsIdGetter,
                                  java.util.function.Function<T, String> taskDefinitionKeyGetter,
                                  java.util.function.Function<T, String> assigneeGetter,
                                  java.util.function.BiConsumer<T, ApplyPageResp> applySetter,
                                  java.util.function.BiConsumer<T, String> assigneeTextSetter) {
        if (page == null || page.getRecords() == null) {
            return;
        }
        log.info("任务业务信息回填: rows={}", page.getRecords().size());
        Set<String> procInsIds = new HashSet<>();
        for (T row : page.getRecords()) {
            String procInsId = procInsIdGetter.apply(row);
            if (procInsId != null && !procInsId.isEmpty()) {
                procInsIds.add(procInsId);
            }
        }
        Map<String, ApplyPageResp> applyMap = applyService.selectByProcInsIdsWithProcess(procInsIds).stream()
                .collect(Collectors.toMap(ApplyPageResp::getProcInsId, a -> a, (a, b) -> a));
        Set<String> processCodes = new HashSet<>();
        for (ApplyPageResp apply : applyMap.values()) {
            if (apply.getDesignCode() != null && !apply.getDesignCode().isEmpty()) {
                processCodes.add(apply.getDesignCode());
            }
        }
        Map<String, List<FlowableNodeConfig>> nodeMap = nodeConfigService.groupByProcessCode(processCodes);
        for (T row : page.getRecords()) {
            ApplyPageResp apply = applyMap.get(procInsIdGetter.apply(row));
            if (apply == null) {
                continue;
            }
            applySetter.accept(row, apply);
            assigneeTextSetter.accept(row, nodeConfigService.calcAssigneeText(
                    taskDefinitionKeyGetter.apply(row), assigneeGetter.apply(row), apply.getStartUserId(),
                    nodeMap.get(apply.getDesignCode())));
        }
    }

    /**
     * 记录审批意见
     */
    private void recordApproval(String taskId, ApprovalAction action, String comment, String targetUserId, TaskResp task) {
        try {
            String procInsId = procInsIdOf(task);
            FlowableApproval approval = new FlowableApproval();
            approval.setTaskId(taskId);
            approval.setProcInsId(procInsId != null ? procInsId : "");
            approval.setApproverId(IdentityContext.getUserCode());
            approval.setAction(action.name());
            approval.setComment(comment);
            approval.setTargetUserId(targetUserId);
            if (task != null) {
                approval.setNodeKey(task.getTaskDefinitionKey());
                approval.setNodeName(task.getTaskName());
            }
            // 通过 procInsId 查找关联的 apply
            if (procInsId != null && !procInsId.isEmpty()) {
                FlowableApply apply = applyService.selectByProcInsId(procInsId);
                if (apply != null) {
                    approval.setApplyId(apply.getId());
                }
            }
            approvalService.insert(approval);
        } catch (Exception e) {
            log.error("记录审批意见失败: taskId={}, action={}", taskId, action, e);
        }
    }

    /**
     * 查询任务详情用于审批意见落库节点信息，失败或任务不存在时返回 null，不阻断主流程
     */
    private TaskResp getTaskInfo(String taskId) {
        try {
            TaskIdReq taskIdReq = new TaskIdReq();
            taskIdReq.setTaskId(taskId);
            return flowableClient.getTask().info(taskIdReq).getData();
        } catch (Exception e) {
            log.error("查询任务详情失败: taskId={}", taskId, e);
            return null;
        }
    }

    /** 任务详情的流程实例 ID，任务缺失时返回 null（供状态同步/抄送/回调/提醒等挂接复用） */
    private String procInsIdOf(TaskResp task) {
        return task != null ? task.getProcessInstanceId() : null;
    }

    /**
     * 若流程实例已无活动任务，则按指定状态更新申请单（用于审批通过后判断流程是否结束）
     */
    private void updateApplyStatusIfEnded(String procInsId, ApplyStatus status) {
        if (procInsId == null || procInsId.isEmpty()) {
            return;
        }
        try {
            com.wkclz.flowable.client.bean.req.ProcInsIdsReq activeReq = new com.wkclz.flowable.client.bean.req.ProcInsIdsReq();
            activeReq.setProcessInstanceIds(java.util.Collections.singletonList(procInsId));
            List<?> activeTasks = flowableClient.getTask().activeTaskList(activeReq).getData();
            if (activeTasks != null && !activeTasks.isEmpty()) {
                return; // 流程仍有活动任务，未结束
            }
            FlowableApply apply = applyService.updateStatusByProcInsId(procInsId, status.name());
            if (apply != null) {
                log.info("流程结束，更新申请单状态: applyId={}, status={}", apply.getId(), status);
                // 状态同步成功后触发流程结束回调（apply 为更新前查到的申请单；内部全量降级，不影响审批语义）
                callbackService.onProcessEnd(apply, status);
            }
        } catch (Exception e) {
            log.error("检查流程结束状态失败: procInsId={}", procInsId, e);
        }
    }
}
