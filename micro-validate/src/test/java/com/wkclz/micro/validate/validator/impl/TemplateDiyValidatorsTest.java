package com.wkclz.micro.validate.validator.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 模板验证器（正则）与自定义验证器（JS 函数）测试
 */
class TemplateDiyValidatorsTest {

    @Test
    void templateShouldValidate() {
        TemplateValidator validator = new TemplateValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("[0-9]+", null)));
        assertNull(validator.validate("", ValidatorTestSupport.dto("[0-9]+", null)));
        assertEquals("验证规则配置错误：缺少正则表达式模板",
                validator.validate("123", ValidatorTestSupport.dto(null, null)));
        assertEquals("格式不符合要求",
                validator.validate("abc", ValidatorTestSupport.dto("[0-9]+", null)));
        assertNull(validator.validate("123", ValidatorTestSupport.dto("[0-9]+", null)));
        assertEquals("验证规则配置错误：正则表达式无效",
                validator.validate("123", ValidatorTestSupport.dto("[unclosed", null)));
    }

    @Test
    void diyShouldSkipBlankValue() {
        DiyValidator validator = new DiyValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto("[0-9]+", null, "function f(p){return 'true';}", "字段")));
        assertNull(validator.validate("", ValidatorTestSupport.dto("[0-9]+", null, "function f(p){return 'true';}", "字段")));
    }

    @Test
    void diyShouldRejectPatternMismatch() {
        DiyValidator validator = new DiyValidator();
        assertEquals("格式错误",
                validator.validate("abc", ValidatorTestSupport.dto("[0-9]+", "格式错误", null, "字段")));
    }

    @Test
    void diyShouldPassWhenPatternMatchedAndNoFunction() {
        DiyValidator validator = new DiyValidator();
        assertNull(validator.validate("123", ValidatorTestSupport.dto("[0-9]+", "格式错误", " ", "字段")));
    }

    @Test
    void diyShouldPassWhenFunctionReturnsTrue() {
        DiyValidator validator = new DiyValidator();
        String function = "function checkName(p){ return String(p.get('name')) === 'ok' ? 'true' : ''; }";
        assertNull(validator.validate("{\"name\":\"ok\"}", ValidatorTestSupport.dto(null, "验证失败", function, "名称")));
    }

    @Test
    void diyShouldUseMsgTemplateWhenFunctionReturnsBlank() {
        DiyValidator validator = new DiyValidator();
        String function = "function checkName(p){ return ''; }";
        String result = validator.validate("{\"name\":\"bad\"}", ValidatorTestSupport.dto(null, "模板消息", function, "名称"));
        assertEquals("模板消息", result);
    }

    @Test
    void diyShouldFallbackFieldNameWhenFunctionBlankAndNoMsgTemplate() {
        DiyValidator validator = new DiyValidator();
        String function = "function checkName(p){ return ''; }";
        String result = validator.validate("{\"name\":\"bad\"}", ValidatorTestSupport.dto(null, null, function, "名称"));
        assertEquals("名称 验证失败", result);
    }

    @Test
    void diyShouldReturnCustomFunctionMessage() {
        DiyValidator validator = new DiyValidator();
        String function = "function checkName(p){ return String(p.get('name')) === 'ok' ? 'true' : '名称不合法'; }";
        String result = validator.validate("{\"name\":\"bad\"}", ValidatorTestSupport.dto(null, "模板消息", function, "名称"));
        assertEquals("名称不合法", result);
    }

}
