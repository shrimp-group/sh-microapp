package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "流程版本历史查询")
public class ProcessVersionListReq {
    @NotBlank(message = "processCode 不能为空")
    @Schema(description = "流程编码")
    private String processCode;
}
