package com.wkclz.micro.flowable.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wkclz.flowable.client.bean.resp.TaskResp;
import com.wkclz.micro.flowable.bean.dto.FlowableNodeTransitionContext;
import com.wkclz.micro.flowable.bean.dto.FlowableProcessEndContext;
import com.wkclz.micro.flowable.bean.entity.FlowableApply;
import com.wkclz.micro.flowable.bean.entity.FlowableErrorLog;
import com.wkclz.micro.flowable.bean.enums.ApprovalAction;
import com.wkclz.micro.flowable.bean.enums.ApplyStatus;
import com.wkclz.micro.flowable.bean.enums.ErrorType;
import com.wkclz.micro.flowable.bean.enums.HandleStatus;
import com.wkclz.micro.flowable.spi.FlowableCallbackSpi;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalDateTime;

/**
 * 业务回调服务：组装上下文并遍历已注册 FlowableCallbackSpi 逐个回调，
 * 任一 SPI 失败降级落 flowable_error_log（CALLBACK_ERROR/PENDING）后继续后续 SPI，
 * 回调链路任何失败不影响审批主流程；SPI 未注册时整体 no-op
 */
@Slf4j
@Service
public class FlowableCallbackService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Resource
    private ObjectProvider<FlowableCallbackSpi> spiProvider;
    @Resource
    private FlowableErrorLogService errorLogService;

    /**
     * 流程结束回调：申请单为 null 时跳过，逐个调用 SPI，失败降级继续后续 SPI
     */
    public void onProcessEnd(FlowableApply apply, ApplyStatus status) {
        log.info("流程结束回调: procInsId={}, status={}", apply != null ? apply.getProcInsId() : null, status);
        if (apply == null) {
            return;
        }
        FlowableProcessEndContext context = processEndContext(apply, status);
        for (FlowableCallbackSpi spi : spiProvider.stream().toList()) {
            try {
                spi.onProcessEnd(context);
            } catch (Exception e) {
                log.error("流程结束回调失败: spi={}, procInsId={}", spi.getClass().getSimpleName(), context.getProcInsId(), e);
                saveErrorLog(context, spi.getClass().getSimpleName(), e);
            }
        }
    }

    /**
     * 节点流转回调：申请单为 null 时跳过，task 为 null 时 nodeKey/nodeName 为 null，失败降级继续后续 SPI
     */
    public void onNodeTransition(FlowableApply apply, TaskResp task, ApprovalAction action) {
        log.info("节点流转回调: procInsId={}, action={}", apply != null ? apply.getProcInsId() : null, action);
        if (apply == null) {
            return;
        }
        FlowableNodeTransitionContext context = nodeTransitionContext(apply, task, action);
        for (FlowableCallbackSpi spi : spiProvider.stream().toList()) {
            try {
                spi.onNodeTransition(context);
            } catch (Exception e) {
                log.error("节点流转回调失败: spi={}, procInsId={}", spi.getClass().getSimpleName(), context.getProcInsId(), e);
                saveErrorLog(context, spi.getClass().getSimpleName(), e);
            }
        }
    }

    /** 组装流程结束上下文：业务字段取自申请单，status 为结束状态 */
    private FlowableProcessEndContext processEndContext(FlowableApply apply, ApplyStatus status) {
        FlowableProcessEndContext context = new FlowableProcessEndContext();
        context.setApplyId(apply.getId());
        context.setApplyCode(apply.getApplyCode());
        context.setProcInsId(apply.getProcInsId());
        context.setDesignCode(apply.getDesignCode());
        context.setBusinessType(apply.getBusinessType());
        context.setBusinessSummary(apply.getBusinessSummary());
        context.setBusinessData(apply.getBusinessData());
        context.setStartUserId(apply.getStartUserId());
        context.setStatus(status.name());
        return context;
    }

    /** 组装节点流转上下文：nodeKey/nodeName 取自任务信息，任务查询失败时为 null */
    private FlowableNodeTransitionContext nodeTransitionContext(FlowableApply apply, TaskResp task, ApprovalAction action) {
        FlowableNodeTransitionContext context = new FlowableNodeTransitionContext();
        context.setApplyId(apply.getId());
        context.setApplyCode(apply.getApplyCode());
        context.setProcInsId(apply.getProcInsId());
        context.setDesignCode(apply.getDesignCode());
        context.setBusinessType(apply.getBusinessType());
        context.setBusinessSummary(apply.getBusinessSummary());
        context.setBusinessData(apply.getBusinessData());
        context.setStartUserId(apply.getStartUserId());
        if (task != null) {
            context.setNodeKey(task.getTaskDefinitionKey());
            context.setNodeName(task.getTaskName());
        }
        context.setAction(action.name());
        return context;
    }

    /**
     * 回调失败兜底落库：requestData=上下文 JSON、errorStack=完整堆栈，
     * 落库本身失败仅 log.error，不再向上抛出
     */
    private void saveErrorLog(Object context, String spiName, Exception e) {
        try {
            FlowableErrorLog errorLog = new FlowableErrorLog();
            errorLog.setErrorType(ErrorType.CALLBACK_ERROR.name());
            errorLog.setClientMethod(spiName);
            String message = spiName + ": " + e.getMessage();
            errorLog.setErrorMessage(message.length() > 1023 ? message.substring(0, 1023) : message);
            errorLog.setRequestData(OBJECT_MAPPER.writeValueAsString(context));
            StringWriter sw = new StringWriter();
            e.printStackTrace(new PrintWriter(sw));
            errorLog.setErrorStack(sw.toString());
            errorLog.setOccurTime(LocalDateTime.now());
            errorLog.setHandleStatus(HandleStatus.PENDING.name());
            if (context instanceof FlowableProcessEndContext c) {
                errorLog.setProcInsId(c.getProcInsId());
                errorLog.setApplyId(c.getApplyId());
            } else if (context instanceof FlowableNodeTransitionContext c) {
                errorLog.setProcInsId(c.getProcInsId());
                errorLog.setApplyId(c.getApplyId());
            }
            errorLogService.insert(errorLog);
        } catch (Exception ex) {
            log.error("回调异常日志落库失败: spi={}", spiName, ex);
        }
    }
}
