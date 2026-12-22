package com.wkclz.micro.flowable.config;

import org.junit.jupiter.api.Test;
import org.springframework.util.PropertyPlaceholderHelper;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 通知配置默认值测试：字段初始化值与 @Value 默认值保持一致，非容器场景直接构造断言；
 * 另验证 @Value 默认值中单层大括号占位符（{nodeName} 等）经 Spring 占位符解析后保持字面量
 */
class FlowableNotifyPropertiesTest {

    @Test
    void defaultsShouldAlignWithSpecifiedValues() {
        FlowableNotifyProperties properties = new FlowableNotifyProperties();
        assertEquals(1, properties.getEnabled());
        assertEquals(30, properties.getUrgeIntervalMinutes());
        assertEquals("您有新的审批待办", properties.getTodoTitle());
        assertEquals("{processName}：{businessSummary}，当前节点 {nodeName}，请及时处理", properties.getTodoContent());
        assertEquals("审批催办提醒", properties.getUrgeTitle());
        assertEquals("您在 {processName} 的待办被催办，当前节点 {nodeName}，请尽快处理", properties.getUrgeContent());
        assertEquals("", properties.getExtUrl());
    }

    @Test
    void valuePlaceholderShouldKeepLiteralBracesInDefault() {
        // @Value 解析器仅识别 ${} 占位符，默认值中的单层 {xxx} 不被二次解析
        PropertyPlaceholderHelper helper = new PropertyPlaceholderHelper("${", "}", ":", null, true);
        String resolved = helper.replacePlaceholders(
                "${sh.flowable.notify.todo-content:{processName}：{businessSummary}，当前节点 {nodeName}，请及时处理}",
                key -> null);
        assertEquals("{processName}：{businessSummary}，当前节点 {nodeName}，请及时处理", resolved);
    }
}

