package com.wkclz.micro.form.bean.req;

import com.wkclz.micro.form.bean.entity.FormField;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "字段集整版保存请求（仅 DRAFT 可写，事务内全量替换）")
public class FieldSaveReq {

    @NotBlank(message = "表单编码不能为空")
    @Schema(description = "表单编码")
    private String formCode;

    @NotNull(message = "版本号不能为空")
    @Schema(description = "业务版本号")
    private Integer version;

    @NotNull(message = "字段集不能为空")
    @Schema(description = "字段集（整版提交，空数组表示清空）")
    private List<FormField> fields;
}
