package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "节点配置更新请求")
public class NodeUpdateReq {
    @NotNull(message = "id 不能为空")
    @Schema(description = "节点配置 ID")
    private Long id;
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
    @NotNull(message = "version 不能为空")
    @Schema(description = "乐观锁版本")
    private Integer version;
}
