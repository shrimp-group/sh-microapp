package com.wkclz.micro.flowable.bean.req;

import com.wkclz.web.bean.PageReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "回调配置分页查询")
public class CallbackConfigPageReq extends PageReq {
    @Schema(description = "流程编码（必填）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String processCode;
    @Schema(description = "节点 key（空=不过滤，含流程级配置）")
    private String nodeKey;
    @Schema(description = "事件订阅：ALL/PROCESS_END/NODE_TRANSITION")
    private String eventType;
    @Schema(description = "启用开关：1=启用/0=停用")
    private Integer enabled;
}
