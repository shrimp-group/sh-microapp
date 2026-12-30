package com.wkclz.micro.form.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "表单修改请求（改名/启停，表单编码不可变更，需携带 version 乐观锁）")
public class FormInfoUpdateReq {

    @NotNull(message = "id 不能为空")
    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "表单状态 ENABLED=启用 DISABLED=停用")
    private String formStatus;

    @Schema(description = "乐观锁版本号")
    private Integer version;
}
