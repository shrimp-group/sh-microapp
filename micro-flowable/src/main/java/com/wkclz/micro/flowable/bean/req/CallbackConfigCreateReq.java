package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "回调配置新增请求")
public class CallbackConfigCreateReq {
    @Schema(description = "流程编码（必填）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String processCode;
    @Schema(description = "节点 key，空=流程级配置")
    private String nodeKey;
    @Schema(description = "事件订阅：ALL（默认）/PROCESS_END/NODE_TRANSITION；节点级配置不支持 PROCESS_END")
    private String eventType;
    @Schema(description = "业务方 REST 接口地址（必填，http/https）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String callbackUrl;
    @Schema(description = "签名密钥，可空；非空则回调带签名头")
    private String callbackSecret;
    @Schema(description = "启用开关：1=启用（默认）/0=停用")
    private Integer enabled;
    @Schema(description = "备注")
    private String remark;
}
