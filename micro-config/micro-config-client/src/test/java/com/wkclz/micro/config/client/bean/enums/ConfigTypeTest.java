package com.wkclz.micro.config.client.bean.enums;

import com.wkclz.core.exception.ValidationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 配置类型枚举：名称匹配（忽略大小写）、未知类型拒绝、desc 暴露
 */
class ConfigTypeTest {

    @Test
    void ofShouldMatchIgnoreCase() {
        assertEquals(ConfigType.STRING, ConfigType.of("string"));
        assertEquals(ConfigType.JSON, ConfigType.of("JSON"));
        assertEquals(ConfigType.TEXT, ConfigType.of("Text"));
    }

    @Test
    void ofShouldRejectUnknown() {
        assertThrows(ValidationException.class, () -> ConfigType.of("BAD"));
    }

    @Test
    void descShouldBeExposed() {
        assertEquals("字符串", ConfigType.STRING.getDesc());
        assertEquals("文本", ConfigType.TEXT.getDesc());
    }

}
