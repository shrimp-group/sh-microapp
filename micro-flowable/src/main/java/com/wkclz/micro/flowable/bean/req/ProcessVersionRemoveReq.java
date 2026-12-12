package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "流程版本删除请求")
public class ProcessVersionRemoveReq {

    @NotNull(message = "id 不能为空")
    @Schema(description = "流程主表 ID")
    private Long id;

    @NotNull(message = "processVersion 不能为空")
    @Schema(description = "业务版本号")
    private Integer processVersion;

    @Schema(description = "是否级联删除历史（默认 false：保留历史，该版本存在运行实例时引擎拒绝；true：级联删除运行实例与全部历史）")
    private Boolean cascade;
}
