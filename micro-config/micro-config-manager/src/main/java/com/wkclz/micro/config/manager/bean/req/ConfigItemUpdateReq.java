package com.wkclz.micro.config.manager.bean.req;

import com.wkclz.web.bean.UpdateReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 配置项修改请求（configKey 不可修改，请求值忽略，以库中原值为准）
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "配置项修改请求")
public class ConfigItemUpdateReq extends UpdateReq {

    @Schema(description = "配置键（不可修改，请求值忽略）")
    private String configKey;

    @Schema(description = "配置值（传 null 表示清空，可空性由 nullable 约束）")
    private String configValue;

    @Schema(description = "类型 STRING/INT/LONG/DOUBLE/BOOLEAN/JSON/TEXT，留空保持原值")
    private String configType;

    @Schema(description = "描述（传 null 表示清空）")
    private String description;

    @Schema(description = "是否可空 1-可空 0-不可空，留空保持原值")
    private Integer nullable;

    @Schema(description = "验证正则（传 null 表示清空，空则不校验）")
    private String verifyRegex;

    @Schema(description = "验证函数（SpEL，#value 引用原值，返回 Boolean；传 null 表示清空）")
    private String verifyFun;

    @Schema(description = "排序，留空保持原值")
    private Integer sort;

    @Schema(description = "备注（传 null 表示清空）")
    private String remark;

}
