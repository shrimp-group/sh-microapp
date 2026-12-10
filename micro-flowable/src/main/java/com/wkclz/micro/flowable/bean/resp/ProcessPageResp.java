package com.wkclz.micro.flowable.bean.resp;

import com.wkclz.web.bean.EntityResp;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "流程分页响应（一条流程一条记录，聚合最新版本）")
public class ProcessPageResp extends EntityResp {
    @Schema(description = "流程编码")
    private String processCode;
    @Schema(description = "流程名称")
    private String processName;
    @Schema(description = "流程分类")
    private String category;
    @Schema(description = "分类名称")
    private String categoryName;
    @Schema(description = "最新版本号")
    private Integer processVersion;
    @Schema(description = "最新版本状态：DRAFT/DEPLOYED/DISABLED")
    private String status;
}
