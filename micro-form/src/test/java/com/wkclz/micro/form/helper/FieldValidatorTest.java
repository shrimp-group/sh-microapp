package com.wkclz.micro.form.helper;

import com.wkclz.micro.form.bean.entity.FormField;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * FieldValidator 单元测试：必填/未知字段/按类型类型检查/props 约束/选项合法性，fail-fast 语义
 */
class FieldValidatorTest {

    private FormField field(String fieldCode, String fieldType, String label) {
        FormField field = new FormField();
        field.setFieldCode(fieldCode);
        field.setFieldType(fieldType);
        field.setLabel(label);
        field.setRequired(0);
        return field;
    }

    private FormField requiredField(String fieldCode, String fieldType, String label) {
        FormField field = field(fieldCode, fieldType, label);
        field.setRequired(1);
        return field;
    }

    @Test
    void validateShouldReturnNullWhenFieldsEmpty() {
        assertNull(FieldValidator.validate(List.of(), Map.of("x", 1)));
        assertNull(FieldValidator.validate(null, Map.of()));
    }

    @Test
    void validateShouldReturnNullWhenAllPass() {
        List<FormField> fields = List.of(requiredField("userName", "INPUT", "用户名"));
        assertNull(FieldValidator.validate(fields, Map.of("userName", "张三")));
    }

    @Test
    void requiredShouldFailOnNullAndEmptyString() {
        List<FormField> fields = List.of(requiredField("userName", "INPUT", "用户名"));
        assertEquals("【用户名】不能为空", FieldValidator.validate(fields, new HashMap<>()));
        assertEquals("【用户名】不能为空", FieldValidator.validate(fields, Map.of("userName", "")));
        // data 为 null 视为空提交
        assertEquals("【用户名】不能为空", FieldValidator.validate(fields, null));
    }

    @Test
    void requiredMessageShouldFallbackToFieldCodeWhenLabelBlank() {
        List<FormField> fields = List.of(requiredField("userName", "INPUT", " "));
        assertEquals("【userName】不能为空", FieldValidator.validate(fields, new HashMap<>()));
    }

    @Test
    void unknownFieldShouldBeRejected() {
        List<FormField> fields = List.of(field("userName", "INPUT", "用户名"));
        assertEquals("未知字段 extra", FieldValidator.validate(fields, Map.of("userName", "a", "extra", 1)));
    }

    @Test
    void optionalBlankValueShouldSkipTypeAndPropsChecks() {
        // 非必填空值跳过类型与 props 校验
        List<FormField> fields = List.of(field("age", "NUMBER", "年龄"));
        assertNull(FieldValidator.validate(fields, new HashMap<>()));
    }

    @Test
    void numberShouldAcceptNumberAndNumericString() {
        List<FormField> fields = List.of(field("age", "NUMBER", "年龄"));
        assertNull(FieldValidator.validate(fields, Map.of("age", 18)));
        assertNull(FieldValidator.validate(fields, Map.of("age", 18.5)));
        assertNull(FieldValidator.validate(fields, Map.of("age", "18.5")));
        assertEquals("【年龄】须为数字", FieldValidator.validate(fields, Map.of("age", "abc")));
        assertEquals("【年龄】须为数字", FieldValidator.validate(fields, Map.of("age", List.of(1))));
    }

    @Test
    void dateShouldMatchStrictFormat() {
        List<FormField> fields = List.of(field("birthday", "DATE", "生日"));
        assertNull(FieldValidator.validate(fields, Map.of("birthday", "2026-12-30")));
        assertEquals("【生日】须为日期，格式 yyyy-MM-dd", FieldValidator.validate(fields, Map.of("birthday", "2026-12-3")));
        assertEquals("【生日】须为日期，格式 yyyy-MM-dd", FieldValidator.validate(fields, Map.of("birthday", "2026/12/30")));
        assertEquals("【生日】须为日期，格式 yyyy-MM-dd", FieldValidator.validate(fields, Map.of("birthday", 1)));
    }

    @Test
    void datetimeShouldAllowOptionalSeconds() {
        List<FormField> fields = List.of(field("createdAt", "DATETIME", "时间"));
        assertNull(FieldValidator.validate(fields, Map.of("createdAt", "2026-12-30 10:20:30")));
        assertNull(FieldValidator.validate(fields, Map.of("createdAt", "2026-12-30 10:20")));
        assertEquals("【时间】须为日期时间，格式 yyyy-MM-dd HH:mm:ss", FieldValidator.validate(fields, Map.of("createdAt", "2026-12-30")));
        assertEquals("【时间】须为日期时间，格式 yyyy-MM-dd HH:mm:ss", FieldValidator.validate(fields, Map.of("createdAt", "2026-12-30T10:20:30")));
        // 非字符串取值直接拒绝
        assertEquals("【时间】须为日期时间，格式 yyyy-MM-dd HH:mm:ss", FieldValidator.validate(fields, Map.of("createdAt", 1)));
    }

    @Test
    void inputAndTextareaShouldRequireString() {
        List<FormField> input = List.of(field("userName", "INPUT", "用户名"));
        assertNull(FieldValidator.validate(input, Map.of("userName", "张三")));
        assertEquals("【用户名】须为字符串", FieldValidator.validate(input, Map.of("userName", 1)));

        List<FormField> textarea = List.of(field("summary", "TEXTAREA", "简介"));
        assertNull(FieldValidator.validate(textarea, Map.of("summary", "内容")));
        assertEquals("【简介】须为字符串", FieldValidator.validate(textarea, Map.of("summary", 1)));
    }

    @Test
    void switchShouldAcceptBooleanOrZeroOne() {
        List<FormField> fields = List.of(field("enabled", "SWITCH", "开关"));
        assertNull(FieldValidator.validate(fields, Map.of("enabled", true)));
        assertNull(FieldValidator.validate(fields, Map.of("enabled", false)));
        assertNull(FieldValidator.validate(fields, Map.of("enabled", 1)));
        assertNull(FieldValidator.validate(fields, Map.of("enabled", 0)));
        assertEquals("【开关】须为布尔值", FieldValidator.validate(fields, Map.of("enabled", 2)));
        assertEquals("【开关】须为布尔值", FieldValidator.validate(fields, Map.of("enabled", "true")));
    }

    @Test
    void selectAndRadioShouldRejectCollectionValue() {
        List<FormField> select = List.of(field("level", "SELECT", "等级"));
        assertNull(FieldValidator.validate(select, Map.of("level", "A")));
        assertEquals("【等级】须为单选值", FieldValidator.validate(select, Map.of("level", List.of("A"))));
        assertEquals("【等级】须为单选值", FieldValidator.validate(select, Map.of("level", Map.of("a", 1))));

        List<FormField> radio = List.of(field("gender", "RADIO", "性别"));
        assertNull(FieldValidator.validate(radio, Map.of("gender", "M")));
        assertEquals("【性别】须为单选值", FieldValidator.validate(radio, Map.of("gender", List.of("M"))));
    }

    @Test
    void checkboxShouldRequireArray() {
        List<FormField> fields = List.of(field("tags", "CHECKBOX", "标签"));
        assertNull(FieldValidator.validate(fields, Map.of("tags", List.of("a", "b"))));
        assertEquals("【标签】须为数组", FieldValidator.validate(fields, Map.of("tags", "a")));
    }

    @Test
    void maxLengthShouldLimitStringLength() {
        FormField field = field("userName", "INPUT", "用户名");
        field.setPropsJson("{\"maxLength\": 3}");
        List<FormField> fields = List.of(field);
        assertNull(FieldValidator.validate(fields, Map.of("userName", "abc")));
        assertEquals("【用户名】长度不能超过 3", FieldValidator.validate(fields, Map.of("userName", "abcd")));
    }

    @Test
    void patternShouldFullMatchString() {
        FormField field = field("mobile", "INPUT", "手机号");
        field.setPropsJson("{\"pattern\": \"^1[3-9]\\\\d{9}$\"}");
        List<FormField> fields = List.of(field);
        assertNull(FieldValidator.validate(fields, Map.of("mobile", "13800138000")));
        assertEquals("【手机号】格式不正确", FieldValidator.validate(fields, Map.of("mobile", "123")));
    }

    @Test
    void numberRangeShouldRespectMinAndMax() {
        FormField field = field("age", "NUMBER", "年龄");
        field.setPropsJson("{\"min\": 1, \"max\": 100}");
        List<FormField> fields = List.of(field);
        assertNull(FieldValidator.validate(fields, Map.of("age", 50)));
        assertEquals("【年龄】不能小于 1", FieldValidator.validate(fields, Map.of("age", 0)));
        assertEquals("【年龄】不能大于 100", FieldValidator.validate(fields, Map.of("age", 101)));
        assertEquals("【年龄】不能小于 1", FieldValidator.validate(fields, Map.of("age", "0.5")));
    }

    @Test
    void optionsShouldConstrainSelectRadioAndCheckbox() {
        String options = "{\"options\": [{\"value\": \"A\", \"label\": \"选项A\"}, {\"value\": \"B\", \"label\": \"选项B\"}]}";

        FormField select = field("level", "SELECT", "等级");
        select.setPropsJson(options);
        assertNull(FieldValidator.validate(List.of(select), Map.of("level", "A")));
        assertEquals("【等级】的值不在选项内", FieldValidator.validate(List.of(select), Map.of("level", "C")));

        FormField radio = field("gender", "RADIO", "性别");
        radio.setPropsJson(options);
        assertNull(FieldValidator.validate(List.of(radio), Map.of("gender", "B")));
        assertEquals("【性别】的值不在选项内", FieldValidator.validate(List.of(radio), Map.of("gender", "M")));

        FormField checkbox = field("tags", "CHECKBOX", "标签");
        checkbox.setPropsJson(options);
        assertNull(FieldValidator.validate(List.of(checkbox), Map.of("tags", List.of("A", "B"))));
        assertEquals("【标签】的值不在选项内", FieldValidator.validate(List.of(checkbox), Map.of("tags", List.of("A", "C"))));
    }

    @Test
    void emptyOptionsShouldSkipValueDomainCheck() {
        FormField select = field("level", "SELECT", "等级");
        select.setPropsJson("{\"options\": []}");
        List<FormField> fields = List.of(select);
        assertNull(FieldValidator.validate(fields, Map.of("level", "ANY")));
    }

    @Test
    void optionsShouldNotApplyToNonOptionFieldTypes() {
        // 非 SELECT/RADIO/CHECKBOX 类型即使携带 options 属性也不做值域校验
        FormField input = field("userName", "INPUT", "用户名");
        input.setPropsJson("{\"options\": [{\"value\": \"A\", \"label\": \"选项A\"}]}");
        List<FormField> fields = List.of(input);
        assertNull(FieldValidator.validate(fields, Map.of("userName", "任意值")));
    }

    @Test
    void dictTypeWithoutOptionsShouldSkipValueDomainCheck() {
        // P1 边界：仅 dict_type 无静态 options 时不校验值域
        FormField select = field("level", "SELECT", "等级");
        select.setDictType("level_dict");
        List<FormField> fields = List.of(select);
        assertNull(FieldValidator.validate(fields, Map.of("level", "ANY")));
    }

    @Test
    void brokenPropsJsonShouldBeTreatedAsNoConstraints() {
        FormField field = field("userName", "INPUT", "用户名");
        field.setPropsJson("not-json");
        List<FormField> fields = List.of(field);
        assertNull(FieldValidator.validate(fields, Map.of("userName", "任意超长内容")));
    }

    @Test
    void failFastShouldReturnFirstErrorByFieldOrder() {
        FormField first = requiredField("userName", "INPUT", "用户名");
        FormField second = field("age", "NUMBER", "年龄");
        second.setPropsJson("{\"min\": 1}");
        List<FormField> fields = List.of(first, second);
        assertEquals("【用户名】不能为空", FieldValidator.validate(fields, Map.of("age", 0)));
    }

    @Test
    void propsChecksShouldApplyInDeclaredOrder() {
        // maxLength 命中后不再检查 pattern（fail-fast）
        FormField field = field("userName", "INPUT", "用户名");
        field.setPropsJson("{\"maxLength\": 2, \"pattern\": \"^\\\\d+$\"}");
        List<FormField> fields = List.of(field);
        assertEquals("【用户名】长度不能超过 2", FieldValidator.validate(fields, Map.of("userName", "abcd")));
        assertNull(FieldValidator.validate(fields, Map.of("userName", "12")));
    }

}
