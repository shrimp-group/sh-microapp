package com.wkclz.micro.form.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "表单创建请求（自动创建 v1 草稿版本）")
public class FormInfoCreateReq {

    @NotBlank(message = "表单编码不能为空")
    @Schema(description = "表单编码")
    private String formCode;

    @NotBlank(message = "表单名称不能为空")
    @Schema(description = "表单名称")
    private String formName;
}
