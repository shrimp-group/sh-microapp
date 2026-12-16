package com.wkclz.micro.shorturl.bean.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 短链状态枚举单元测试（纯 JUnit5，无 Spring 上下文）
 */
class SuLinkStatusEnumTest {

    @Test
    void ofShouldReturnEnabledWhenCode1() {
        assertEquals(SuLinkStatusEnum.ENABLED, SuLinkStatusEnum.of(1));
    }

    @Test
    void ofShouldReturnDisabledWhenCode0() {
        assertEquals(SuLinkStatusEnum.DISABLED, SuLinkStatusEnum.of(0));
    }

    @Test
    void ofShouldReturnNullWhenCodeNull() {
        assertNull(SuLinkStatusEnum.of(null));
    }

    @Test
    void ofShouldReturnNullWhenCodeNotMatched() {
        assertNull(SuLinkStatusEnum.of(2));
    }

    @Test
    void getterShouldReturnCodeAndDesc() {
        assertEquals(1, SuLinkStatusEnum.ENABLED.getCode());
        assertEquals("启用", SuLinkStatusEnum.ENABLED.getDesc());
        assertEquals(0, SuLinkStatusEnum.DISABLED.getCode());
        assertEquals("停用", SuLinkStatusEnum.DISABLED.getDesc());
    }

}
