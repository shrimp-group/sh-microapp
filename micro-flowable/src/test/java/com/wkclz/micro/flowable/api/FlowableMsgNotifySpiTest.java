package com.wkclz.micro.flowable.api;

import com.wkclz.micro.flowable.bean.dto.FlowableNotifyContext;
import com.wkclz.micro.flowable.config.FlowableNotifyProperties;
import com.wkclz.micro.msg.api.MsgApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 消息中心默认通知实现单元测试（mock MsgApi）
 * 覆盖：待办/催办模板渲染、ext-url 模板空传 null/配置后渲染 {procInsId}、toUserCodes 透传、空目标跳过、null 字段渲染为空串
 */
@ExtendWith(MockitoExtension.class)
class FlowableMsgNotifySpiTest {

    @Mock
    private MsgApi msgApi;

    private FlowableMsgNotifySpi spi;

    @BeforeEach
    void setUp() {
        spi = new FlowableMsgNotifySpi();
        ReflectionTestUtils.setField(spi, "msgApi", msgApi);
        ReflectionTestUtils.setField(spi, "notifyProperties", new FlowableNotifyProperties());
    }

    private FlowableNotifyContext context() {
        FlowableNotifyContext context = new FlowableNotifyContext();
        context.setProcInsId("PI1");
        context.setProcessName("请假审批");
        context.setBusinessSummary("年假 3 天");
        context.setStartUserId("U001");
        context.setNodeKey("task_1");
        context.setNodeName("部门审批");
        context.setToUserCodes(List.of("U002", "U003"));
        return context;
    }

    @Test
    void onTodoCreatedShouldRenderTemplateAndSend() {
        spi.onTodoCreated(context());

        ArgumentCaptor<String> title = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> content = ArgumentCaptor.forClass(String.class);
        verify(msgApi).sentMsg(title.capture(), content.capture(), isNull(), eq(List.of("U002", "U003")));
        assertEquals("您有新的审批待办", title.getValue());
        assertEquals("请假审批：年假 3 天，当前节点 部门审批，请及时处理", content.getValue());
    }

    @Test
    void onUrgeShouldRenderTemplateAndSend() {
        spi.onUrge(context());

        ArgumentCaptor<String> content = ArgumentCaptor.forClass(String.class);
        verify(msgApi).sentMsg(eq("审批催办提醒"), content.capture(), isNull(), eq(List.of("U002", "U003")));
        assertEquals("您在 请假审批 的待办被催办，当前节点 部门审批，请尽快处理", content.getValue());
    }

    @Test
    void onTodoCreatedShouldRenderExtUrlWhenTemplateConfigured() {
        FlowableNotifyProperties properties = new FlowableNotifyProperties();
        properties.setExtUrl("https://app/flowable?procInsId={procInsId}");
        ReflectionTestUtils.setField(spi, "notifyProperties", properties);

        spi.onTodoCreated(context());

        verify(msgApi).sentMsg(anyString(), anyString(), eq("https://app/flowable?procInsId=PI1"), anyList());
    }

    @Test
    void onTodoCreatedShouldSkipWhenToUserCodesEmpty() {
        FlowableNotifyContext context = context();
        context.setToUserCodes(List.of());

        spi.onTodoCreated(context);
        spi.onUrge(context);

        verifyNoInteractions(msgApi);
    }

    @Test
    void onTodoCreatedShouldSkipWhenToUserCodesNull() {
        FlowableNotifyContext context = context();
        context.setToUserCodes(null);

        spi.onTodoCreated(context);
        spi.onUrge(context);

        verifyNoInteractions(msgApi);
    }

    @Test
    void onTodoCreatedShouldRenderNullFieldsAsEmpty() {
        FlowableNotifyContext context = new FlowableNotifyContext();
        context.setToUserCodes(List.of("U002"));

        spi.onTodoCreated(context);

        verify(msgApi).sentMsg(eq("您有新的审批待办"), eq("：，当前节点 ，请及时处理"), isNull(), eq(List.of("U002")));
    }
}
