package com.wkclz.micro.config.manager.helper;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.config.manager.bean.entity.ConfigItem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 配置值校验链单元测试：非空 → 正则 → SpEL 函数各失败与通过分支
 */
class ConfigVerifyHelperTest {

    private final ConfigVerifyHelper helper = new ConfigVerifyHelper();

    private ConfigItem item(String key, Integer nullable, String regex, String fun) {
        ConfigItem item = new ConfigItem();
        item.setConfigKey(key);
        item.setNullable(nullable);
        item.setVerifyRegex(regex);
        item.setVerifyFun(fun);
        return item;
    }

    @Test
    void shouldRejectNullableWhenValueNull() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> helper.verify(item("greeting.name", 0, null, null), null));
        assertEquals("配置[greeting.name]不可为空", ex.getMessage());
    }

    @Test
    void shouldRejectNullableWhenValueEmptyOrBlank() {
        // 空串与纯空白均视为空值
        assertEquals("配置[k]不可为空", assertThrows(ValidationException.class,
            () -> helper.verify(item("k", 0, null, null), "")).getMessage());
        assertThrows(ValidationException.class,
            () -> helper.verify(item("k", 0, "^\\d+$", "#value.length() > 0"), " "));
    }

    @Test
    void shouldSkipRegexAndFunWhenValueBlank() {
        // nullable=1 时空值不参与正则/函数校验
        assertDoesNotThrow(() -> helper.verify(item("k", 1, "^\\d+$", "#value.length() > 0"), ""));
        assertDoesNotThrow(() -> helper.verify(item("k", null, "^\\d+$", "#value.length() > 0"), null));
    }

    @Test
    void shouldRejectRegexMismatch() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> helper.verify(item("k", 1, "^\\d+$", null), "abc"));
        assertEquals("配置[k]不满足正则校验", ex.getMessage());
    }

    @Test
    void shouldPassRegexMatch() {
        assertDoesNotThrow(() -> helper.verify(item("k", 1, "^[a-z]+$", null), "abc"));
    }

    @Test
    void shouldRejectInvalidRegex() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> helper.verify(item("k", 1, "[", null), "abc"));
        assertEquals("配置[k]正则表达式非法", ex.getMessage());
    }

    @Test
    void shouldRejectFunFalse() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> helper.verify(item("k", 1, null, "#value.length() >= 3"), "ab"));
        assertEquals("配置[k]不满足函数校验", ex.getMessage());
    }

    @Test
    void shouldPassFunTrue() {
        // #value.length() 方法调用验证 StandardEvaluationContext 支持
        assertDoesNotThrow(() -> helper.verify(item("k", 1, "^[a-z]+$", "#value.length() >= 3"), "abc"));
    }

    @Test
    void shouldRejectInvalidFunSyntax() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> helper.verify(item("k", 1, null, "#value.("), "abc"));
        assertEquals("配置[k]验证函数非法", ex.getMessage());
    }

    @Test
    void shouldRejectFunNonBooleanResult() {
        // 返回 Integer 而非 Boolean：视为未通过
        ValidationException ex = assertThrows(ValidationException.class,
            () -> helper.verify(item("k", 1, null, "#value.length()"), "abc"));
        assertEquals("配置[k]不满足函数校验", ex.getMessage());
    }

    @Test
    void shouldRejectFunEvaluationFailure() {
        // 被调方法抛出运行时异常：视为未通过
        ValidationException ex = assertThrows(ValidationException.class,
            () -> helper.verify(item("k", 1, null, "#value.charAt(100)"), "abc"));
        assertEquals("配置[k]不满足函数校验", ex.getMessage());
        assertTrue(ex.getMessage().contains("函数校验"));
    }

}
