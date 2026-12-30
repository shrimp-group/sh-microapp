package com.wkclz.micro.form.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "客户端渲染定义查询请求")
public class CommonFormDetailReq {

    @NotBlank(message = "表单编码不能为空")
    @Schema(description = "表单编码")
    private String formCode;
}
