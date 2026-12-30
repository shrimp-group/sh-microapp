package com.wkclz.micro.validate.validator.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 常用格式验证器测试：必填/邮箱/手机号/域名/IP/身份证/URL/JSON
 */
class FormatValidatorsTest {

    @Test
    void requiredShouldRejectBlank() {
        RequiredValidator validator = new RequiredValidator();
        assertEquals("该字段为必填项", validator.validate(null, ValidatorTestSupport.dto(null, null)));
        assertEquals("该字段为必填项", validator.validate("  ", ValidatorTestSupport.dto(null, null)));
        assertNull(validator.validate("x", ValidatorTestSupport.dto(null, null)));
    }

    @Test
    void emailShouldValidate() {
        EmailValidator validator = new EmailValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto(null, "邮箱错误")));
        assertNull(validator.validate("dev@example.com", ValidatorTestSupport.dto(null, "邮箱错误")));
        assertEquals("邮箱错误", validator.validate("not-email", ValidatorTestSupport.dto(null, "邮箱错误")));
    }

    @Test
    void mobileShouldValidate() {
        MobileValidator validator = new MobileValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto(null, "手机号错误")));
        assertNull(validator.validate("13800138000", ValidatorTestSupport.dto(null, "手机号错误")));
        assertEquals("手机号错误", validator.validate("123456", ValidatorTestSupport.dto(null, "手机号错误")));
    }

    @Test
    void domainShouldValidate() {
        DomainValidator validator = new DomainValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto(null, "域名错误")));
        assertNull(validator.validate("www.example.com", ValidatorTestSupport.dto(null, "域名错误")));
        assertEquals("域名错误", validator.validate("nodot", ValidatorTestSupport.dto(null, "域名错误")));
    }

    @Test
    void ipShouldValidate() {
        IpValidator validator = new IpValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto(null, "IP错误")));
        assertNull(validator.validate("127.0.0.1", ValidatorTestSupport.dto(null, "IP错误")));
        assertEquals("IP错误", validator.validate("999.1.1.1", ValidatorTestSupport.dto(null, "IP错误")));
    }

    @Test
    void idCardShouldValidate() {
        IdCardValidator validator = new IdCardValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto(null, null)));
        assertNull(validator.validate("123456789012345", ValidatorTestSupport.dto(null, null)));
        assertNull(validator.validate("12345678901234567X", ValidatorTestSupport.dto(null, null)));
        assertNull(validator.validate("123456789012345678", ValidatorTestSupport.dto(null, null)));
        assertEquals("身份证号格式不正确", validator.validate("12345", ValidatorTestSupport.dto(null, null)));
    }

    @Test
    void urlShouldValidate() {
        UrlValidator validator = new UrlValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto(null, null)));
        assertNull(validator.validate("https://www.example.com/a", ValidatorTestSupport.dto(null, null)));
        assertNull(validator.validate("ftp://files.example.com", ValidatorTestSupport.dto(null, null)));
        assertEquals("URL 格式不正确", validator.validate("www.example.com", ValidatorTestSupport.dto(null, null)));
    }

    @Test
    void jsonShouldValidate() {
        JsonValidator validator = new JsonValidator();
        assertNull(validator.validate(null, ValidatorTestSupport.dto(null, null)));
        assertNull(validator.validate("{\"a\":1}", ValidatorTestSupport.dto(null, null)));
        assertNull(validator.validate("[1,2]", ValidatorTestSupport.dto(null, null)));
        assertEquals("JSON 格式不正确", validator.validate("{invalid", ValidatorTestSupport.dto(null, null)));
    }

}
