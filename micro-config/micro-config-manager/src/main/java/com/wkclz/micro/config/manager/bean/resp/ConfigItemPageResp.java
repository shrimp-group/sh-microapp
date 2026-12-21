package com.wkclz.micro.config.manager.bean.resp;

import com.wkclz.micro.config.manager.bean.entity.ConfigItem;
import com.wkclz.tool.utils.BeanUtil;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Description: 配置项分页/详情响应
 * @author wangkaicun
 */
@Data
@Schema(description = "配置项分页响应")
public class ConfigItemPageResp implements Serializable {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "配置键")
    private String configKey;

    @Schema(description = "配置值")
    private String configValue;

    @Schema(description = "类型 STRING/INT/LONG/DOUBLE/BOOLEAN/JSON/TEXT")
    private String configType;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "是否可空 0-不可空 1-可空")
    private Integer nullable;

    @Schema(description = "验证正则")
    private String verifyRegex;

    @Schema(description = "验证函数（SpEL）")
    private String verifyFun;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "数据版本")
    private Integer version;

    @Schema(description = "修改时间")
    private LocalDateTime updateTime;

    public static ConfigItemPageResp copy(ConfigItem source) {
        return BeanUtil.cp(source, ConfigItemPageResp.class);
    }

}
