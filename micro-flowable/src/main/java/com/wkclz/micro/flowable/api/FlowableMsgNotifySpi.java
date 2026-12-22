package com.wkclz.micro.flowable.api;

import com.wkclz.micro.msg.api.MsgApi;
import com.wkclz.micro.flowable.bean.dto.FlowableNotifyContext;
import com.wkclz.micro.flowable.config.FlowableNotifyProperties;
import com.wkclz.micro.flowable.spi.FlowableNotifySpi;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * 消息通知默认实现（消息中心）：经 micro-msg MsgApi 发送站内消息，
 * 标题/内容/跳转链接按 FlowableNotifyProperties 模板渲染占位符；异常直接上抛，由上层通知服务全量降级。
 * 放置于 api 包：承载"默认对外通知出口"语义，与 MsgApi 在 micro-msg 中的位置对齐；
 * 经 FlowableAutoConfig @Bean + @ConditionalOnMissingBean 注册，业务系统自定义 FlowableNotifySpi 时自动退位
 */
@Slf4j
public class FlowableMsgNotifySpi implements FlowableNotifySpi {

    private static final String PLACEHOLDER_PROCESS_NAME = "{processName}";
    private static final String PLACEHOLDER_BUSINESS_SUMMARY = "{businessSummary}";
    private static final String PLACEHOLDER_NODE_NAME = "{nodeName}";
    private static final String PLACEHOLDER_START_USER_ID = "{startUserId}";
    private static final String PLACEHOLDER_PROC_INS_ID = "{procInsId}";

    @Resource
    private MsgApi msgApi;
    @Resource
    private FlowableNotifyProperties notifyProperties;

    @Override
    public void onTodoCreated(FlowableNotifyContext context) {
        if (skipOnEmptyTargets(context)) {
            return;
        }
        log.info("待办提醒发送: procInsId={}, nodeKey={}, toUserCodes={}",
                context.getProcInsId(), context.getNodeKey(), context.getToUserCodes());
        msgApi.sentMsg(render(notifyProperties.getTodoTitle(), context),
                render(notifyProperties.getTodoContent(), context),
                renderExtUrl(context), context.getToUserCodes());
    }

    @Override
    public void onUrge(FlowableNotifyContext context) {
        if (skipOnEmptyTargets(context)) {
            return;
        }
        log.info("催办通知发送: procInsId={}, nodeKey={}, toUserCodes={}",
                context.getProcInsId(), context.getNodeKey(), context.getToUserCodes());
        msgApi.sentMsg(render(notifyProperties.getUrgeTitle(), context),
                render(notifyProperties.getUrgeContent(), context),
                renderExtUrl(context), context.getToUserCodes());
    }

    /** 目标为空跳过不发送（避免空通知），返回是否跳过 */
    private boolean skipOnEmptyTargets(FlowableNotifyContext context) {
        List<String> toUserCodes = context.getToUserCodes();
        if (toUserCodes == null || toUserCodes.isEmpty()) {
            log.info("通知目标为空，跳过发送: procInsId={}, nodeKey={}", context.getProcInsId(), context.getNodeKey());
            return true;
        }
        return false;
    }

    /** 模板占位符渲染：替换 {processName}/{businessSummary}/{nodeName}/{startUserId}，null 字段渲染为空串 */
    private String render(String template, FlowableNotifyContext context) {
        return template
                .replace(PLACEHOLDER_PROCESS_NAME, nullSafe(context.getProcessName()))
                .replace(PLACEHOLDER_BUSINESS_SUMMARY, nullSafe(context.getBusinessSummary()))
                .replace(PLACEHOLDER_NODE_NAME, nullSafe(context.getNodeName()))
                .replace(PLACEHOLDER_START_USER_ID, nullSafe(context.getStartUserId()));
    }

    /** 跳转链接渲染：模板为空传 null（消息不设链接），否则渲染 {procInsId} */
    private String renderExtUrl(FlowableNotifyContext context) {
        String extUrl = notifyProperties.getExtUrl();
        if (extUrl == null || extUrl.isEmpty()) {
            return null;
        }
        return extUrl.replace(PLACEHOLDER_PROC_INS_ID, nullSafe(context.getProcInsId()));
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
