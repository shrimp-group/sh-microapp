package com.wkclz.micro.flowable.spi;

import com.wkclz.micro.flowable.bean.dto.FlowableNodeTransitionContext;
import com.wkclz.micro.flowable.bean.dto.FlowableProcessEndContext;

/**
 * 业务回调 SPI 接口
 * 流程结束（审批通过/驳回/终止/撤回）与节点流转（通过/驳回）时机由业务系统消费联动业务单据：
 * 业务系统实现本接口并注册为 Spring Bean，micro-flowable 在现有状态同步点与审批动作成功后调用；
 * 支持多个实现并存，各实现自行按 businessType 过滤处理自身业务；
 * 回调失败由 micro-flowable 全量降级（落 flowable_error_log 兜底），不影响审批主流程；
 * 业务系统未实现本接口时，所有回调点静默跳过（no-op），无异常、无错误日志
 */
public interface FlowableCallbackSpi {

    /**
     * 流程结束回调：状态为 APPROVED/REJECTED/TERMINATED/WITHDRAWN 之一，由业务系统实现消费流程结果联动业务单据
     *
     * @param context 流程结束上下文（业务字段取自申请单，status 为结束状态）
     */
    void onProcessEnd(FlowableProcessEndContext context);

    /**
     * 节点流转回调：审批动作（通过/驳回）成功流转后触发（可选实现，default 空实现）
     *
     * @param context 节点流转上下文（nodeKey/nodeName 取自动作前查询的任务信息，action 为 APPROVE/REJECT）
     */
    default void onNodeTransition(FlowableNodeTransitionContext context) {
    }
}
