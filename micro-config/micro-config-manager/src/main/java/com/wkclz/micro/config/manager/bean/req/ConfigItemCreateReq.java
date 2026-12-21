package com.wkclz.micro.config.manager.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * Description: 配置项新增请求
 * @author wangkaicun
 */
@Data
@Schema(description = "配置项新增请求")
public class ConfigItemCreateReq implements Serializable {

    @NotBlank(message = "配置键不能为空")
    @Schema(description = "配置键（字母开头，仅含字母/数字/点号/下划线/中划线，长度 2~128）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String configKey;

    @Schema(description = "配置值")
    private String configValue;

    @Schema(description = "类型 STRING/INT/LONG/DOUBLE/BOOLEAN/JSON/TEXT，默认 STRING")
    private String configType;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "是否可空 1-可空（默认） 0-不可空")
    private Integer nullable;

    @Schema(description = "验证正则，空则不校验")
    private String verifyRegex;

    @Schema(description = "验证函数（SpEL，#value 引用原值，返回 Boolean），空则不校验")
    private String verifyFun;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "备注")
    private String remark;

}
