package com.wkclz.micro.flowable.bean.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "流程详情响应（主表 + 指定版本）")
public class ProcessInfoResp extends ProcessPageResp {
    @Schema(description = "BPMN XML 内容")
    private String xmlContent;
    @Schema(description = "关联表单 key")
    private String formKey;
    @Schema(description = "版本行 ID（供保存/部署回传）")
    private Long versionRowId;
    @Schema(description = "版本行乐观锁版本（供保存回传）")
    private Integer versionRowVersion;
    @Schema(description = "节点配置列表")
    private List<NodeConfigResp> nodes;
}
