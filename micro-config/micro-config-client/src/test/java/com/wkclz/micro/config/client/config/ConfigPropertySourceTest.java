package com.wkclz.micro.config.client.config;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 配置属性源：名称、属性读写与活跃值视图同一实例
 */
class ConfigPropertySourceTest {

    @Test
    void shouldExposeNamePropertyAndValueView() {
        Map<String, Object> source = new ConcurrentHashMap<>();
        ConfigPropertySource propertySource = new ConfigPropertySource(source);
        assertEquals("microConfigPropertySource", propertySource.getName());
        source.put("k", "v");
        assertEquals("v", propertySource.getProperty("k"));
        assertTrue(propertySource.containsProperty("k"));
        assertFalse(propertySource.containsProperty("x"));
        assertSame(source, propertySource.valueView());
    }

}
