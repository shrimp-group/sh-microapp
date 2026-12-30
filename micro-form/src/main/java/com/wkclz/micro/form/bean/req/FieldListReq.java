package com.wkclz.micro.form.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "字段集查询请求（设计器回显/历史版本查看）")
public class FieldListReq {

    @NotBlank(message = "表单编码不能为空")
    @Schema(description = "表单编码")
    private String formCode;

    @NotNull(message = "版本号不能为空")
    @Schema(description = "业务版本号")
    private Integer version;
}
