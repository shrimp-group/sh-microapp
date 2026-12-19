package com.wkclz.micro.flowable.bean.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 节点流转回调上下文（FlowableCallbackSpi.onNodeTransition 入参）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "节点流转回调上下文")
public class FlowableNodeTransitionContext implements Serializable {

    @Schema(description = "申请单 ID")
    private Long applyId;

    @Schema(description = "申请单号")
    private String applyCode;

    @Schema(description = "flowable 流程实例 ID")
    private String procInsId;

    @Schema(description = "关联流程设计编码")
    private String designCode;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "申请内容摘要")
    private String businessSummary;

    @Schema(description = "业务表单数据 JSON")
    private String businessData;

    @Schema(description = "发起人用户 ID")
    private String startUserId;

    @Schema(description = "节点 key（任务查询失败时为 null）")
    private String nodeKey;

    @Schema(description = "节点名称（任务查询失败时为 null）")
    private String nodeName;

    @Schema(description = "审批动作：APPROVE/REJECT")
    private String action;
}
