package com.wkclz.micro.shorturl.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 短网址配置单元测试（纯 JUnit5，无 Spring 上下文）
 */
class ShorturlConfigTest {

    @Test
    void shouldDefaultDomainNullAndCodeLength6() {
        ShorturlConfig config = new ShorturlConfig();
        assertNull(config.getDomain());
        assertEquals(6, config.getCodeLength());
    }

    @Test
    void setterShouldTakeEffect() {
        ShorturlConfig config = new ShorturlConfig();
        config.setDomain("https://s.example.com");
        config.setCodeLength(8);
        assertEquals("https://s.example.com", config.getDomain());
        assertEquals(8, config.getCodeLength());
    }

}
