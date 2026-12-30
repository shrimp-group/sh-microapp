package com.wkclz.micro.form.bean.resp;

import com.wkclz.micro.form.bean.entity.FormField;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "客户端渲染定义响应（当前 PUBLISHED 版本 + 字段集）")
public class CommonFormDetailResp {

    @Schema(description = "表单编码")
    private String formCode;

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "当前 PUBLISHED 业务版本号")
    private Integer version;

    @Schema(description = "字段集（按 sort 排序）")
    private List<FormField> fields;
}
