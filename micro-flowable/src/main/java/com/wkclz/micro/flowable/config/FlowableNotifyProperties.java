package com.wkclz.micro.flowable.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * 消息通知配置：总开关、催办频控间隔、提醒/催办标题内容模板（占位符渲染由默认实现 FlowableMsgNotifySpi 负责）
 * 字段初始化值与 @Value 默认值保持一致：非容器场景（单测构造）可断言默认值
 */
@Data
@Configuration
public class FlowableNotifyProperties {

    @Value("${sh.flowable.notify.enabled:1}")
    private int enabled = 1;

    @Value("${sh.flowable.notify.urge-interval-minutes:30}")
    private int urgeIntervalMinutes = 30;

    @Value("${sh.flowable.notify.todo-title:您有新的审批待办}")
    private String todoTitle = "您有新的审批待办";

    @Value("${sh.flowable.notify.todo-content:{processName}：{businessSummary}，当前节点 {nodeName}，请及时处理}")
    private String todoContent = "{processName}：{businessSummary}，当前节点 {nodeName}，请及时处理";

    @Value("${sh.flowable.notify.urge-title:审批催办提醒}")
    private String urgeTitle = "审批催办提醒";

    @Value("${sh.flowable.notify.urge-content:您在 {processName} 的待办被催办，当前节点 {nodeName}，请尽快处理}")
    private String urgeContent = "您在 {processName} 的待办被催办，当前节点 {nodeName}，请尽快处理";

    @Value("${sh.flowable.notify.ext-url:}")
    private String extUrl = "";
}
