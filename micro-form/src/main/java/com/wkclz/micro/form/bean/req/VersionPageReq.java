package com.wkclz.micro.form.bean.req;

import com.wkclz.web.bean.PageReq;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "版本分页查询请求（按表单编码过滤）")
public class VersionPageReq extends PageReq {

    @NotBlank(message = "表单编码不能为空")
    @Schema(description = "表单编码")
    private String formCode;
}
