package com.wkclz.micro.flowable.bean.resp;

import com.wkclz.web.bean.EntityResp;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "流程版本响应")
public class ProcessVersionResp extends EntityResp {
    @Schema(description = "流程编码")
    private String processCode;
    @Schema(description = "版本号")
    private Integer processVersion;
    @Schema(description = "状态：DRAFT/DEPLOYED/DISABLED")
    private String status;
    @Schema(description = "部署 ID")
    private String deployId;
    @Schema(description = "流程定义 ID")
    private String procDefId;
}
