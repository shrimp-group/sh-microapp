package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "任务减签请求")
public class TaskRemoveSignReq {
    @NotBlank(message = "任务 ID 不能为空")
    @Schema(description = "任务 ID")
    private String taskId;
    @NotEmpty(message = "待移除的已加签且未审批用户 ID 列表不能为空")
    @Schema(description = "待移除的已加签且未审批用户 ID 列表")
    private List<String> userIds;
    @Schema(description = "减签说明")
    private String comment;
}
