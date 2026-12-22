package com.wkclz.micro.flowable.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 流程通知记录（待办提醒/催办落库，(proc_ins_id, node_key, user_code, notify_type) 幂等唯一）
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Schema(description = "流程通知记录")
public class FlowableNotifyRecord extends BaseEntity {

    @Schema(description = "通知类型：TODO=待办提醒/URGE=催办")
    private String notifyType;

    @Schema(description = "流程实例 ID")
    private String procInsId;

    @Schema(description = "节点 key")
    private String nodeKey;

    @Schema(description = "通知目标用户")
    private String userCode;

    @Schema(description = "通知时间")
    private LocalDateTime notifyTime;

    @Schema(description = "租户编码")
    private String tenantCode;
}
