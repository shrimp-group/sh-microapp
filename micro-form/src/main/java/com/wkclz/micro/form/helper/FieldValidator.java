package com.wkclz.micro.form.helper;

import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.enums.FieldTypeEnum;
import com.wkclz.micro.form.utils.JsonUtils;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 提交数据服务端权威校验器：按字段集（PUBLISHED 版本）对 data 逐字段校验，
 * fail-fast 返回首个错误信息，全部通过返回 null。
 * 校验顺序：逐字段（必填 → 类型 → props 约束 → 选项合法性），最后做 schema 外未知字段拒绝。
 * props_json 解析失败按无约束处理（JsonUtils 记 warn 后回退空 Map）；
 * 仅 dict_type 无静态 options 时不校验值域（P1 边界，字典数据级关联 micro-dict）
 */
public final class FieldValidator {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DATETIME_MINUTE_FORMATTER = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT);

    private FieldValidator() {
    }

    /**
     * 校验提交数据：fail-fast 返回首个错误信息，全部通过返回 null
     */
    public static String validate(List<FormField> fields, Map<String, Object> data) {
        if (CollectionUtils.isEmpty(fields)) {
            return null;
        }
        Map<String, Object> safeData = data == null ? Map.of() : data;
        for (FormField field : fields) {
            String error = validateField(field, safeData.get(field.getFieldCode()));
            if (error != null) {
                return error;
            }
        }
        // schema 外未知字段拒绝
        Set<String> fieldCodes = fields.stream().map(FormField::getFieldCode).collect(Collectors.toSet());
        for (String key : safeData.keySet()) {
            if (!fieldCodes.contains(key)) {
                return "未知字段 " + key;
            }
        }
        return null;
    }

    /** 单字段校验：空值先走必填判断，非必填空值跳过后续校验 */
    private static String validateField(FormField field, Object value) {
        if (value == null || (value instanceof String text && text.isEmpty())) {
            return isRequired(field) ? requiredMsg(field) : null;
        }
        String typeError = validateType(field, value);
        if (typeError != null) {
            return typeError;
        }
        return validateProps(field, value);
    }

    /** 按 field_type 类型检查 */
    private static String validateType(FormField field, Object value) {
        String name = displayName(field);
        return switch (FieldTypeEnum.valueOf(field.getFieldType())) {
            case INPUT, TEXTAREA -> value instanceof String ? null : "【" + name + "】须为字符串";
            case NUMBER -> isNumeric(value) ? null : "【" + name + "】须为数字";
            case DATE -> isDate(value) ? null : "【" + name + "】须为日期，格式 yyyy-MM-dd";
            case DATETIME -> isDatetime(value) ? null : "【" + name + "】须为日期时间，格式 yyyy-MM-dd HH:mm:ss";
            case SWITCH -> isSwitchValue(value) ? null : "【" + name + "】须为布尔值";
            case SELECT, RADIO -> value instanceof Map || value instanceof List ? "【" + name + "】须为单选值" : null;
            case CHECKBOX -> value instanceof List ? null : "【" + name + "】须为数组";
        };
    }

    /** props_json 约束：maxLength（字符串长度）、min/max（NUMBER）、pattern（正则全匹配）、静态 options 选项合法性 */
    private static String validateProps(FormField field, Object value) {
        Map<String, Object> props = JsonUtils.parseMap(field.getPropsJson());
        String name = displayName(field);
        if (value instanceof String text) {
            Integer maxLength = intProp(props, "maxLength");
            if (maxLength != null && text.length() > maxLength) {
                return "【" + name + "】长度不能超过 " + maxLength;
            }
            String pattern = stringProp(props, "pattern");
            if (pattern != null && !Pattern.matches(pattern, text)) {
                return "【" + name + "】格式不正确";
            }
        }
        if (FieldTypeEnum.NUMBER.name().equals(field.getFieldType())) {
            BigDecimal current = new BigDecimal(value.toString());
            BigDecimal min = decimalProp(props, "min");
            if (min != null && current.compareTo(min) < 0) {
                return "【" + name + "】不能小于 " + min;
            }
            BigDecimal max = decimalProp(props, "max");
            if (max != null && current.compareTo(max) > 0) {
                return "【" + name + "】不能大于 " + max;
            }
        }
        return validateOptions(field, value, props);
    }

    /** 选项合法性：静态 options 存在时校验值域；无静态 options（如仅 dict_type）不校验 */
    private static String validateOptions(FormField field, Object value, Map<String, Object> props) {
        List<String> optionValues = optionValues(props);
        if (optionValues.isEmpty()) {
            return null;
        }
        String name = displayName(field);
        String type = field.getFieldType();
        if (FieldTypeEnum.CHECKBOX.name().equals(type)) {
            List<?> items = (List<?>) value;
            for (Object item : items) {
                if (!optionValues.contains(String.valueOf(item))) {
                    return "【" + name + "】的值不在选项内";
                }
            }
            return null;
        }
        if (FieldTypeEnum.SELECT.name().equals(type) || FieldTypeEnum.RADIO.name().equals(type)) {
            return optionValues.contains(String.valueOf(value)) ? null : "【" + name + "】的值不在选项内";
        }
        return null;
    }

    private static boolean isRequired(FormField field) {
        return field.getRequired() != null && field.getRequired() == 1;
    }

    private static String requiredMsg(FormField field) {
        return "【" + displayName(field) + "】不能为空";
    }

    /** 展示名：label 优先，缺省回退 fieldCode */
    private static String displayName(FormField field) {
        return StringUtils.isNotBlank(field.getLabel()) ? field.getLabel() : field.getFieldCode();
    }

    private static boolean isNumeric(Object value) {
        if (value instanceof Number) {
            return true;
        }
        if (!(value instanceof String text)) {
            return false;
        }
        try {
            new BigDecimal(text);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static boolean isDate(Object value) {
        if (!(value instanceof String text)) {
            return false;
        }
        try {
            LocalDate.parse(text, DATE_FORMATTER);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    /** DATETIME 允许秒省略（yyyy-MM-dd HH:mm[:ss]） */
    private static boolean isDatetime(Object value) {
        if (!(value instanceof String text)) {
            return false;
        }
        try {
            LocalDateTime.parse(text, DATETIME_FORMATTER);
            return true;
        } catch (DateTimeParseException e) {
            try {
                LocalDateTime.parse(text, DATETIME_MINUTE_FORMATTER);
                return true;
            } catch (DateTimeParseException ex) {
                return false;
            }
        }
    }

    /** SWITCH 取值：布尔或 0/1 */
    private static boolean isSwitchValue(Object value) {
        if (value instanceof Boolean) {
            return true;
        }
        return value instanceof Number number && (number.intValue() == 0 || number.intValue() == 1);
    }

    private static Integer intProp(Map<String, Object> props, String key) {
        Object value = props.get(key);
        return value instanceof Number number ? number.intValue() : null;
    }

    private static BigDecimal decimalProp(Map<String, Object> props, String key) {
        Object value = props.get(key);
        return value instanceof Number number ? new BigDecimal(number.toString()) : null;
    }

    private static String stringProp(Map<String, Object> props, String key) {
        Object value = props.get(key);
        return value instanceof String text ? text : null;
    }

    /** 静态选项值域（[{value,label}]），无 options 或解析为空时返回空集合 */
    private static List<String> optionValues(Map<String, Object> props) {
        Object options = props.get("options");
        if (!(options instanceof List<?> list) || list.isEmpty()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> option && option.get("value") != null) {
                values.add(String.valueOf(option.get("value")));
            }
        }
        return values;
    }
}
