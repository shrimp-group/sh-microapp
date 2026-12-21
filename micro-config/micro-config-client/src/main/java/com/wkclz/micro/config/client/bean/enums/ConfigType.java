package com.wkclz.micro.config.client.bean.enums;

import com.wkclz.core.exception.ValidationException;
import lombok.Getter;

/**
 * Description: 配置类型枚举（client/manager 共用）
 * @author wangkaicun
 */
@Getter
public enum ConfigType {

    STRING("字符串"),
    INT("整数"),
    LONG("长整数"),
    DOUBLE("小数"),
    BOOLEAN("布尔"),
    JSON("JSON"),
    TEXT("文本");

    private final String desc;

    ConfigType(String desc) {
        this.desc = desc;
    }

    /**
     * 按类型名称匹配（忽略大小写），不支持的类型抛 ValidationException
     */
    public static ConfigType of(String type) {
        for (ConfigType item : values()) {
            if (item.name().equalsIgnoreCase(type)) {
                return item;
            }
        }
        throw ValidationException.of("不支持的配置类型: {}", type);
    }

}
