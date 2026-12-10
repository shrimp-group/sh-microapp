package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "流程保存请求（主表字段走 version 乐观锁，草稿字段走 draftRowVersion 乐观锁）")
public class ProcessUpdateReq {
    @NotNull(message = "id 不能为空")
    @Schema(description = "流程主表 ID")
    private Long id;
    @NotNull(message = "version 不能为空")
    @Schema(description = "主表乐观锁版本")
    private Integer version;
    @Schema(description = "草稿版本行 ID（无草稿时由服务端创建）")
    private Long draftRowId;
    @Schema(description = "草稿版本行乐观锁版本（传 XML/formKey 时必填）")
    private Integer draftRowVersion;
    @Schema(description = "BPMN XML 内容（草稿）")
    private String xmlContent;
    @Schema(description = "流程名称")
    private String processName;
    @Schema(description = "流程分类（分类编码）")
    private String category;
    @Schema(description = "关联表单 key（草稿）")
    private String formKey;
}
