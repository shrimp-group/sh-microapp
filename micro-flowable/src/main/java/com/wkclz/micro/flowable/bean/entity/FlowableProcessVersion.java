package com.wkclz.micro.flowable.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 流程版本表（一行一个版本；草稿 = 最大已占用版本号 + 1，初始草稿 = 1，发布仅翻转状态）
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Schema(description = "流程版本表")
public class FlowableProcessVersion extends BaseEntity {

    @Schema(description = "流程编码")
    private String processCode;

    @Schema(description = "版本号，草稿=最大已占用版本号+1（初始=1）")
    private Integer processVersion;

    @Schema(description = "状态：DRAFT/DEPLOYED/DISABLED")
    private String status;

    @Schema(description = "BPMN XML 快照")
    private String xmlContent;

    @Schema(description = "关联表单 key")
    private String formKey;

    @Schema(description = "引擎部署 ID（部署成功回写）")
    private String deployId;

    @Schema(description = "引擎流程定义 ID（部署成功回写）")
    private String procDefId;

    @Schema(description = "租户编码")
    private String tenantCode;
}
