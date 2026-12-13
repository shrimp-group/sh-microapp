package com.wkclz.micro.flowable.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
@Schema(description = "节点配置")
public class FlowableNodeConfig extends BaseEntity {

    @Schema(description = "关联 process.process_code")
    private String processCode;

    @Schema(description = "版本号（与 flowable_process_version 对应）")
    private Integer processVersion;

    @Schema(description = "节点 ID（BPMN taskDefKey）")
    private String nodeKey;

    @Schema(description = "节点名称")
    private String nodeName;

    @Schema(description = "节点类型：START/APPROVAL/CC/GATEWAY/END/SERVICE/OTHER")
    private String nodeType;

    @Schema(description = "网关出边条件 JSON（GATEWAY 行承载，如 {\"flow_id_1\":\"${amount>1000}\"}）；仅 GATEWAY 有值，随 XML 解析更新，人工不可编辑")
    private String conditionExpr;

    @Schema(description = "审批人类型：USER/ROLE/DEPT/STARTER/LEADER/MULTI_LEADER/SCRIPT")
    private String assigneeType;

    @Schema(description = "审批人配置值（MULTI_LEADER 存级数正整数；SCRIPT 存脚本标识/内容）")
    private String assigneeValue;

    @Schema(description = "空审批人策略：SKIP=跳过（默认）/TO_ADMIN=转管理员/SUSPEND=挂起")
    private String emptyAssigneeStrategy;

    @Schema(description = "审批策略：SINGLE/COUNTERSIGN_ALL/COUNTERSIGN_RATIO/OR_SIGN/SEQUENTIAL，空=SINGLE")
    private String approveStrategy;

    @Schema(description = "会签通过比例（0~1，仅 COUNTERSIGN_RATIO 有效）")
    private java.math.BigDecimal approveRatio;

    @Schema(description = "是否允许发起人自选审批人：0=否（默认）/1=是")
    private Integer allowSelfSelect;

    @Schema(description = "表单字段权限 JSON")
    private String formFields;

    @Schema(description = "节点顺序")
    private Integer orderNum;

    @Schema(description = "租户编码")
    private String tenantCode;
}
