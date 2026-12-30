package com.wkclz.micro.form.bean.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "表单信息响应")
public class FormInfoResp {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "表单编码")
    private String formCode;

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "表单状态 ENABLED=启用 DISABLED=停用")
    private String formStatus;

    @Schema(description = "当前发布版本号，未发布为 0")
    private Integer currentVersion;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "修改时间")
    private LocalDateTime updateTime;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "乐观锁版本号")
    private Integer version;
}
