package com.wkclz.micro.flowable.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 流程主表（一条流程一行，名称唯一持有处）
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Schema(description = "流程主表")
public class FlowableProcess extends BaseEntity {

    @Schema(description = "流程编码（唯一，引擎 definition key）")
    private String processCode;

    @Schema(description = "流程名称")
    private String processName;

    @Schema(description = "流程分类（分类编码）")
    private String category;

    @Schema(description = "租户编码")
    private String tenantCode;
}
