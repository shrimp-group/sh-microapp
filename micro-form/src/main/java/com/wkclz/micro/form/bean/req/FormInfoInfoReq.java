package com.wkclz.micro.form.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "表单详情请求")
public class FormInfoInfoReq {

    @NotNull(message = "id 不能为空")
    @Schema(description = "主键ID")
    private Long id;
}
