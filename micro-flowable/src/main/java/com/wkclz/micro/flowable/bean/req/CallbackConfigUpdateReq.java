package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "回调配置修改请求")
public class CallbackConfigUpdateReq {
    @NotNull(message = "id 不能为空")
    @Schema(description = "配置 ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;
    @NotNull(message = "version 不能为空")
    @Schema(description = "乐观锁版本号", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer version;
    @Schema(description = "流程编码（必填）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String processCode;
    @Schema(description = "节点 key，空=流程级配置（传空可从节点级改回流程级）")
    private String nodeKey;
    @Schema(description = "事件订阅：ALL（默认）/PROCESS_END/NODE_TRANSITION；节点级配置不支持 PROCESS_END")
    private String eventType;
    @Schema(description = "业务方 REST 接口地址（必填，http/https）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String callbackUrl;
    @Schema(description = "签名密钥：null/空串=清空、含*=不变更（回显掩码原样提交）、明文=覆盖")
    private String callbackSecret;
    @Schema(description = "启用开关：1=启用/0=停用")
    private Integer enabled;
    @Schema(description = "备注")
    private String remark;
}
