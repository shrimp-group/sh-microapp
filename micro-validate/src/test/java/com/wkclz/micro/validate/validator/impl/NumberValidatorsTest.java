package com.wkclz.micro.validate.validator.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 数值比较验证器测试：整数/浮点的 大于、大于等于、小于、小于等于
 * 覆盖：空值跳过、非法数值、缺少比较值、边界值、正常通过
 */
class NumberValidatorsTest {

    // ---------- 整数 ----------

    @Test
    void integerGtShouldValidate() {
        IntegerGtValidator validator = new IntegerGtValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("5", null)));
        assertNull(validator.validate(" ", ValidatorTestSupport.dto("5", null)));
        assertEquals("请输入有效的整数", validator.validate("abc", ValidatorTestSupport.dto("5", null)));
        assertEquals("验证规则配置错误：缺少比较值", validator.validate("6", ValidatorTestSupport.dto(null, null)));
        assertEquals("必须大于 5", validator.validate("5", ValidatorTestSupport.dto("5", null)));
        assertNull(validator.validate("6", ValidatorTestSupport.dto("5", null)));
    }

    @Test
    void integerGeShouldValidate() {
        IntegerGeValidator validator = new IntegerGeValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("5", null)));
        assertEquals("请输入有效的整数", validator.validate("x1", ValidatorTestSupport.dto("5", null)));
        assertEquals("验证规则配置错误：缺少比较值", validator.validate("6", ValidatorTestSupport.dto(" ", null)));
        assertEquals("必须大于或等于 5", validator.validate("4", ValidatorTestSupport.dto("5", null)));
        assertNull(validator.validate("5", ValidatorTestSupport.dto("5", null)));
    }

    @Test
    void integerLtShouldValidate() {
        IntegerLtValidator validator = new IntegerLtValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("5", null)));
        assertEquals("请输入有效的整数", validator.validate("abc", ValidatorTestSupport.dto("5", null)));
        assertEquals("验证规则配置错误：缺少比较值", validator.validate("6", ValidatorTestSupport.dto(null, null)));
        assertEquals("必须小于 5", validator.validate("5", ValidatorTestSupport.dto("5", null)));
        assertNull(validator.validate("4", ValidatorTestSupport.dto("5", null)));
    }

    @Test
    void integerLeShouldValidate() {
        IntegerLeValidator validator = new IntegerLeValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("5", null)));
        assertEquals("请输入有效的整数", validator.validate("abc", ValidatorTestSupport.dto("5", null)));
        assertEquals("验证规则配置错误：缺少比较值", validator.validate("6", ValidatorTestSupport.dto(null, null)));
        assertEquals("必须小于或等于 5", validator.validate("6", ValidatorTestSupport.dto("5", null)));
        assertNull(validator.validate("5", ValidatorTestSupport.dto("5", null)));
    }

    // ---------- 浮点数 ----------

    @Test
    void floatGtShouldValidate() {
        FloatGtValidator validator = new FloatGtValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("1.5", null)));
        assertNull(validator.validate("", ValidatorTestSupport.dto("1.5", null)));
        assertEquals("请输入有效的数字", validator.validate("abc", ValidatorTestSupport.dto("1.5", null)));
        assertEquals("验证规则配置错误：缺少比较值", validator.validate("2.0", ValidatorTestSupport.dto(null, null)));
        assertEquals("必须大于 1.5", validator.validate("1.5", ValidatorTestSupport.dto("1.5", null)));
        assertNull(validator.validate("1.6", ValidatorTestSupport.dto("1.5", null)));
    }

    @Test
    void floatGeShouldValidate() {
        FloatGeValidator validator = new FloatGeValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("1.5", null)));
        assertEquals("请输入有效的数字", validator.validate("abc", ValidatorTestSupport.dto("1.5", null)));
        assertEquals("验证规则配置错误：缺少比较值", validator.validate("2.0", ValidatorTestSupport.dto(null, null)));
        assertEquals("必须大于或等于 1.5", validator.validate("1.4", ValidatorTestSupport.dto("1.5", null)));
        assertNull(validator.validate("1.5", ValidatorTestSupport.dto("1.5", null)));
    }

    @Test
    void floatLtShouldValidate() {
        FloatLtValidator validator = new FloatLtValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("1.5", null)));
        assertEquals("请输入有效的数字", validator.validate("abc", ValidatorTestSupport.dto("1.5", null)));
        assertEquals("验证规则配置错误：缺少比较值", validator.validate("2.0", ValidatorTestSupport.dto(null, null)));
        assertEquals("必须小于 1.5", validator.validate("1.5", ValidatorTestSupport.dto("1.5", null)));
        assertNull(validator.validate("1.4", ValidatorTestSupport.dto("1.5", null)));
    }

    @Test
    void floatLeShouldValidate() {
        FloatLeValidator validator = new FloatLeValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("1.5", null)));
        assertEquals("请输入有效的数字", validator.validate("abc", ValidatorTestSupport.dto("1.5", null)));
        assertEquals("验证规则配置错误：缺少比较值", validator.validate("2.0", ValidatorTestSupport.dto(null, null)));
        assertEquals("必须小于或等于 1.5", validator.validate("1.6", ValidatorTestSupport.dto("1.5", null)));
        assertNull(validator.validate("1.5", ValidatorTestSupport.dto("1.5", null)));
    }

}
