package com.wkclz.micro.flowable.spi;

import com.wkclz.micro.flowable.bean.dto.FlowableNotifyContext;

/**
 * 消息通知 SPI 接口
 * 新待办提醒（onTodoCreated）与催办通知（onUrge）由业务系统实现自定义渠道（IM/短信等）：
 * 业务系统实现本接口并注册为 Spring Bean，micro-flowable 在待办检测与催办动作成功后调用；
 * 业务系统未实现本接口时，默认使用内置消息中心实现（micro-msg 站内信，FlowableMsgNotifySpi）；
 * 回调失败由 micro-flowable 全量降级（仅 log.error），不影响发起/审批/催办主流程
 */
public interface FlowableNotifySpi {

    /**
     * 新待办提醒回调：待办检测产生新目标时触发（幂等过滤后），由业务系统实现自定义通知渠道
     *
     * @param context 通知上下文（toUserCodes 为本次需通知的审批人集合）
     */
    default void onTodoCreated(FlowableNotifyContext context) {
    }

    /**
     * 催办通知回调：发起人催办通过频控后触发，由业务系统实现自定义通知渠道
     *
     * @param context 通知上下文（toUserCodes 为当前活动任务全部审批人）
     */
    default void onUrge(FlowableNotifyContext context) {
    }
}
