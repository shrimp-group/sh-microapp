package com.wkclz.micro.validate.validator.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 日期/日期时间/时间验证器测试
 */
class DateTimeValidatorsTest {

    @Test
    void dateShouldValidate() {
        DateValidator validator = new DateValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto(null, "日期错误")));
        assertNull(validator.validate("", ValidatorTestSupport.dto(null, "日期错误")));
        assertNull(validator.validate("2026-01-31", ValidatorTestSupport.dto(null, "日期错误")));
        assertEquals("日期错误", validator.validate("2026-13-01", ValidatorTestSupport.dto(null, "日期错误")));
        assertEquals("日期错误", validator.validate("20260101", ValidatorTestSupport.dto(null, "日期错误")));
    }

    @Test
    void datetimeShouldValidate() {
        DatetimeValidator validator = new DatetimeValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto(null, "日期时间错误")));
        assertNull(validator.validate("2026-01-01 10:30:00", ValidatorTestSupport.dto(null, "日期时间错误")));
        assertEquals("日期时间错误", validator.validate("2026-01-01 10:30", ValidatorTestSupport.dto(null, "日期时间错误")));
    }

    @Test
    void timeShouldValidate() {
        TimeValidator validator = new TimeValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto(null, "时间错误")));
        assertNull(validator.validate("23:59:59", ValidatorTestSupport.dto(null, "时间错误")));
        assertEquals("时间错误", validator.validate("99:00:00", ValidatorTestSupport.dto(null, "时间错误")));
    }

}
