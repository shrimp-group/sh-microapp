package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "流程创建请求")
public class ProcessUploadReq {
    @NotBlank(message = "流程名称不能为空")
    @Schema(description = "流程名称")
    private String processName;
    @Schema(description = "流程编码（不填自动生成）")
    private String processCode;
    @NotBlank(message = "流程分类不能为空")
    @Schema(description = "流程分类（分类编码）")
    private String category;
    @NotBlank(message = "XML 内容不能为空")
    @Schema(description = "BPMN XML 内容")
    private String xmlContent;
    @Schema(description = "关联表单 key")
    private String formKey;
}
