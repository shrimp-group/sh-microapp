package com.wkclz.micro.form.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 表单字段表（form_field），字段随版本存储
 */

@Data
@EqualsAndHashCode(callSuper = false)
public class FormField extends BaseEntity {

    /**
     * 表单编码
     */
    @Schema(description = "表单编码")
    private String formCode;

    /**
     * 业务版本号
     */
    @Schema(description = "业务版本号")
    private Integer formVersion;

    /**
     * 字段编码
     */
    @Schema(description = "字段编码")
    private String fieldCode;

    /**
     * 字段名称
     */
    @Schema(description = "字段名称")
    private String fieldName;

    /**
     * 控件类型
     */
    @Schema(description = "控件类型 INPUT/TEXTAREA/NUMBER/DATE/DATETIME/SELECT/RADIO/CHECKBOX/SWITCH")
    private String fieldType;

    /**
     * 展示标签
     */
    @Schema(description = "展示标签")
    private String label;

    /**
     * 输入提示
     */
    @Schema(description = "输入提示")
    private String placeholder;

    /**
     * 必填 1=必填 0=选填
     */
    @Schema(description = "必填 1=必填 0=选填")
    private Integer required;

    /**
     * 默认值
     */
    @Schema(description = "默认值")
    private String defaultValue;

    /**
     * 字典类型
     */
    @Schema(description = "字典类型")
    private String dictType;

    /**
     * 控件扩展属性 JSON（maxLength/min/max/pattern/options）
     */
    @Schema(description = "控件扩展属性 JSON")
    private String propsJson;

}
