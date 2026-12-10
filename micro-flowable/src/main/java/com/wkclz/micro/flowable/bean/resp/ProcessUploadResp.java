package com.wkclz.micro.flowable.bean.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "流程创建响应")
public class ProcessUploadResp {
    @Schema(description = "流程主表 ID")
    private Long processId;
    @Schema(description = "流程编码")
    private String processCode;
    @Schema(description = "草稿版本号（初始=1）")
    private Integer processVersion;
}
