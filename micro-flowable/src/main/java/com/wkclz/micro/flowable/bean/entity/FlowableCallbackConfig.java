package com.wkclz.micro.flowable.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * HTTP 回调配置（流程级 node_key 为空 / 节点级 node_key 非空，一行一组回调，
 * (process_code, node_key, callback_url, deleted) 唯一）
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Schema(description = "HTTP 回调配置")
public class FlowableCallbackConfig extends BaseEntity {

    @Schema(description = "流程编码")
    private String processCode;

    @Schema(description = "节点 key，NULL=流程级配置（对该流程所有事件生效）")
    private String nodeKey;

    @Schema(description = "事件订阅：ALL/PROCESS_END/NODE_TRANSITION")
    private String eventType;

    @Schema(description = "业务方 REST 接口地址（http/https）")
    private String callbackUrl;

    @Schema(description = "签名密钥，非空则回调带 X-Callback-Timestamp/X-Callback-Sign 签名头")
    private String callbackSecret;

    @Schema(description = "启用开关：1=启用（默认）/0=停用")
    private Integer enabled;

    @Schema(description = "租户编码")
    private String tenantCode;
}
