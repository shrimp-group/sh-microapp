package com.wkclz.micro.form.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 表单数据实例表（form_data）。data_json 为 {"fieldCode": value} 的 JSON 字符串，
 * 提交人/提交时间复用 create_by/create_time
 */

@Data
@EqualsAndHashCode(callSuper = false)
public class FormData extends BaseEntity {

    /**
     * 表单编码
     */
    @Schema(description = "表单编码")
    private String formCode;

    /**
     * 提交时绑定的业务版本号
     */
    @Schema(description = "提交时绑定的业务版本号")
    private Integer formVersion;

    /**
     * 表单数据 JSON
     */
    @Schema(description = "表单数据 JSON（{\"fieldCode\": value}）")
    private String dataJson;

}
