package com.wkclz.micro.flowable.bean.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 消息通知上下文（FlowableNotifySpi 入参，业务字段取自申请单，nodeKey/nodeName 取自实例当前活动任务）
 */
@Data
@Schema(description = "消息通知上下文")
public class FlowableNotifyContext implements Serializable {

    @Schema(description = "申请单 ID")
    private Long applyId;

    @Schema(description = "申请单号")
    private String applyCode;

    @Schema(description = "flowable 流程实例 ID")
    private String procInsId;

    @Schema(description = "关联流程设计编码")
    private String processCode;

    @Schema(description = "流程名称")
    private String processName;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "申请内容摘要")
    private String businessSummary;

    @Schema(description = "发起人用户 ID")
    private String startUserId;

    @Schema(description = "当前节点 key")
    private String nodeKey;

    @Schema(description = "当前节点名称")
    private String nodeName;

    @Schema(description = "通知目标用户列表")
    private List<String> toUserCodes;
}
