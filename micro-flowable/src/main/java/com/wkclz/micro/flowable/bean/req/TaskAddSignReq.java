package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "任务加签请求")
public class TaskAddSignReq {
    @NotBlank(message = "任务 ID 不能为空")
    @Schema(description = "任务 ID")
    private String taskId;
    @NotBlank(message = "加签类型不能为空")
    @Schema(description = "BEFORE=前加签（被加签人先审）/ AFTER=后加签（被加签人后审）")
    private String signType;
    @NotEmpty(message = "被加签人不能为空")
    @Schema(description = "被加签人用户 ID 列表（按顺序依次审批）")
    private List<String> userIds;
    @Schema(description = "加签说明")
    private String comment;
}
