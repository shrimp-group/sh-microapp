package com.wkclz.micro.flowable.bean.req;

import com.wkclz.web.bean.PageReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "流程分页查询")
public class ProcessPageReq extends PageReq {
    @Schema(description = "流程名称（模糊）")
    private String processName;
    @Schema(description = "流程编码（模糊）")
    private String processCode;
    @Schema(description = "流程分类（分类编码）")
    private String category;
    @Schema(description = "最新版本状态")
    private String status;
}
