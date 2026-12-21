package com.wkclz.micro.config.manager.bean.resp;

import com.wkclz.micro.config.manager.bean.entity.ConfigItem;
import com.wkclz.tool.utils.BeanUtil;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * Description: 配置项新增响应
 * @author wangkaicun
 */
@Data
@Schema(description = "配置项新增响应")
public class ConfigItemCreateResp implements Serializable {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "配置键")
    private String configKey;

    public static ConfigItemCreateResp copy(ConfigItem source) {
        return BeanUtil.cp(source, ConfigItemCreateResp.class);
    }

}
