package com.wkclz.micro.flowable.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 抄送记录（CC 节点流转时按节点配置解析目标生成，(proc_ins_id, node_key, cc_user) 幂等唯一）
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Schema(description = "抄送记录")
public class FlowableCcRecord extends BaseEntity {

    @Schema(description = "被抄送人用户编码")
    private String ccUser;

    @Schema(description = "流程实例 ID")
    private String procInsId;

    @Schema(description = "流程定义 ID")
    private String procDefId;

    @Schema(description = "关联 apply.id")
    private Long applyId;

    @Schema(description = "流程编码")
    private String processCode;

    @Schema(description = "流程版本号（生成时最新已发布版本）")
    private Integer processVersion;

    @Schema(description = "抄送节点 key")
    private String nodeKey;

    @Schema(description = "抄送节点名称")
    private String nodeName;

    @Schema(description = "已读标记：0=未读（默认）/1=已读")
    private Integer readFlag;

    @Schema(description = "已读时间")
    private LocalDateTime readTime;

    @Schema(description = "租户编码")
    private String tenantCode;
}
