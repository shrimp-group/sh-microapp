package com.wkclz.micro.validate.validator.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 字符串长度验证器测试：大于、大于等于、小于、小于等于
 */
class StringLengthValidatorsTest {

    @Test
    void stringGtShouldValidate() {
        StringGtValidator validator = new StringGtValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("3", null)));
        assertNull(validator.validate("", ValidatorTestSupport.dto("3", null)));
        assertEquals("验证规则配置错误：缺少长度限制值", validator.validate("abc", ValidatorTestSupport.dto(null, null)));
        assertEquals("验证规则配置错误：长度限制值必须是整数", validator.validate("abc", ValidatorTestSupport.dto("x", null)));
        assertEquals("长度必须大于 3 个字符", validator.validate("abc", ValidatorTestSupport.dto("3", null)));
        assertNull(validator.validate("abcd", ValidatorTestSupport.dto("3", null)));
    }

    @Test
    void stringGeShouldValidate() {
        StringGeValidator validator = new StringGeValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("3", null)));
        assertEquals("验证规则配置错误：缺少长度限制值", validator.validate("abc", ValidatorTestSupport.dto(null, null)));
        assertEquals("验证规则配置错误：长度限制值必须是整数", validator.validate("abc", ValidatorTestSupport.dto("x", null)));
        assertEquals("长度必须大于或等于 3 个字符", validator.validate("ab", ValidatorTestSupport.dto("3", null)));
        assertNull(validator.validate("abc", ValidatorTestSupport.dto("3", null)));
    }

    @Test
    void stringLtShouldValidate() {
        StringLtValidator validator = new StringLtValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("5", null)));
        assertEquals("验证规则配置错误：缺少长度限制值", validator.validate("abc", ValidatorTestSupport.dto(null, null)));
        assertEquals("验证规则配置错误：长度限制值必须是整数", validator.validate("abc", ValidatorTestSupport.dto("x", null)));
        assertEquals("长度必须小于 5 个字符", validator.validate("abcde", ValidatorTestSupport.dto("5", null)));
        assertNull(validator.validate("abcd", ValidatorTestSupport.dto("5", null)));
    }

    @Test
    void stringLeShouldValidate() {
        StringLeValidator validator = new StringLeValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("5", null)));
        assertEquals("验证规则配置错误：缺少长度限制值", validator.validate("abc", ValidatorTestSupport.dto(null, null)));
        assertEquals("验证规则配置错误：长度限制值必须是整数", validator.validate("abc", ValidatorTestSupport.dto("x", null)));
        assertEquals("长度必须小于或等于 5 个字符", validator.validate("abcdef", ValidatorTestSupport.dto("5", null)));
        assertNull(validator.validate("abcde", ValidatorTestSupport.dto("5", null)));
    }

}
