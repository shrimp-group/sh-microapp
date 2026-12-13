package com.wkclz.micro.flowable.bean.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "流程申请自选节点响应")
public class ApplyNodeResp {
    @Schema(description = "节点 key")
    private String nodeKey;
    @Schema(description = "节点名称")
    private String nodeName;
    @Schema(description = "是否允许发起人自选审批人：0=否（默认）/1=是")
    private Integer allowSelfSelect;
}
