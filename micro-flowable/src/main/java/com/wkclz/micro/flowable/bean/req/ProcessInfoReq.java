package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "流程详情查询")
public class ProcessInfoReq {
    @NotNull(message = "id 不能为空")
    @Schema(description = "流程主表 ID")
    private Long id;
    @Schema(description = "版本号（缺省：草稿优先，无草稿取最新已发布）")
    private Integer processVersion;
}
