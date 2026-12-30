package com.wkclz.micro.form.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Map;

@Data
@Schema(description = "数据实例提交请求（按 PUBLISHED 版本字段集服务端权威校验，fail-fast）")
public class DataSubmitReq {

    @NotBlank(message = "表单编码不能为空")
    @Schema(description = "表单编码")
    private String formCode;

    @Schema(description = "表单数据（fieldCode → 值）")
    private Map<String, Object> data;
}
