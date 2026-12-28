package com.wkclz.micro.flowable.bean.resp;

import com.wkclz.web.bean.EntityResp;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "回调配置响应")
public class CallbackConfigResp extends EntityResp {
    @Schema(description = "流程编码")
    private String processCode;
    @Schema(description = "节点 key，NULL=流程级配置")
    private String nodeKey;
    @Schema(description = "事件订阅：ALL/PROCESS_END/NODE_TRANSITION")
    private String eventType;
    @Schema(description = "业务方 REST 接口地址")
    private String callbackUrl;
    @Schema(description = "签名密钥掩码（SQL 层脱敏，有值固定为 ******；提交含 *=不变更，明文=覆盖，空=清空）")
    private String callbackSecret;
    @Schema(description = "启用开关：1=启用/0=停用")
    private Integer enabled;
}
