package com.wkclz.micro.form.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 表单主表（form_info）
 */

@Data
@EqualsAndHashCode(callSuper = false)
public class FormInfo extends BaseEntity {

    /**
     * 表单编码
     */
    @Schema(description = "表单编码")
    private String formCode;

    /**
     * 表单名称
     */
    @Schema(description = "表单名称")
    private String formName;

    /**
     * 表单状态 ENABLED/DISABLED
     */
    @Schema(description = "表单状态 ENABLED=启用 DISABLED=停用")
    private String formStatus;

    /**
     * 当前发布版本号，未发布为 0
     */
    @Schema(description = "当前发布版本号，未发布为 0")
    private Integer currentVersion;

}
