package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "节点配置列表查询")
public class NodeListReq {
    @NotBlank(message = "processCode 不能为空")
    @Schema(description = "流程编码")
    private String processCode;
    @Schema(description = "版本号（缺省：草稿优先，无草稿取最新已发布）")
    private Integer processVersion;
}
