package com.wkclz.micro.config.client.bean.dto;

import com.wkclz.micro.config.client.bean.enums.ConfigType;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Description: 配置快照条目（key/原始值/类型），快照容器与 PropertySource 共用的数据单元
 * @author wangkaicun
 */
@Getter
@AllArgsConstructor
public class ConfigSnapshot {

    private final String key;
    private final String value;
    private final ConfigType type;

}
