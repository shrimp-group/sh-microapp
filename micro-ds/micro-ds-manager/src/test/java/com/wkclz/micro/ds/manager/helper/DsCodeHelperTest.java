package com.wkclz.micro.ds.manager.helper;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 数据源编码工具单元测试（纯 JUnit5，无 Spring 上下文）
 */
class DsCodeHelperTest {

    @Test
    void randomCodeShouldUseLowercaseAlnumWithoutConfusable() {
        // 6 位随机码：仅小写字母数字，不含 o/l/0/1 与大写
        String code = DsCodeHelper.randomCode();
        assertEquals(6, code.length());
        assertTrue(code.matches("[a-z0-9]+"));
        assertFalse(code.matches(".*[ol01].*"));
    }

    @Test
    void randomCodeWithFixedRandomShouldBeDeterministic() {
        assertEquals(DsCodeHelper.randomCode(8, new Random(42)), DsCodeHelper.randomCode(8, new Random(42)));
        assertEquals(8, DsCodeHelper.randomCode(8, new Random(42)).length());
    }

    @Test
    void isValidFormatShouldAcceptValidCodes() {
        assertTrue(DsCodeHelper.isValidFormat("ab"));
        assertTrue(DsCodeHelper.isValidFormat("order_db-1"));
        assertTrue(DsCodeHelper.isValidFormat("A".repeat(64)));
    }

    @Test
    void isValidFormatShouldRejectInvalidCodes() {
        // 数字/下划线开头、非法字符、长度 1 或 65、null 均拒绝
        assertFalse(DsCodeHelper.isValidFormat("1abc"));
        assertFalse(DsCodeHelper.isValidFormat("_abc"));
        assertFalse(DsCodeHelper.isValidFormat("order.db"));
        assertFalse(DsCodeHelper.isValidFormat("a"));
        assertFalse(DsCodeHelper.isValidFormat("a".repeat(65)));
        assertFalse(DsCodeHelper.isValidFormat(null));
    }

    @Test
    void privateConstructorShouldBeInvokable() throws Exception {
        var ctor = DsCodeHelper.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        assertNotNull(ctor.newInstance());
    }

}
