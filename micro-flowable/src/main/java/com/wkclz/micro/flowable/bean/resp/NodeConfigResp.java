package com.wkclz.micro.flowable.bean.resp;

import com.wkclz.web.bean.EntityResp;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "节点配置响应")
public class NodeConfigResp extends EntityResp {
    @Schema(description = "流程编码")
    private String processCode;
    @Schema(description = "版本号")
    private Integer processVersion;
    @Schema(description = "节点 key")
    private String nodeKey;
    @Schema(description = "节点名称")
    private String nodeName;
    @Schema(description = "节点类型：START/APPROVAL/CC/GATEWAY/END/SERVICE/OTHER")
    private String nodeType;
    @Schema(description = "网关出边条件 JSON（仅 GATEWAY 有值，随 XML 解析更新）")
    private String conditionExpr;
    @Schema(description = "审批人类型")
    private String assigneeType;
    @Schema(description = "审批人配置值")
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
}
