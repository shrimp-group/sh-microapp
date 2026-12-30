package com.wkclz.micro.validate.validator.impl;

import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;

/**
 * 验证器测试支撑：构造验证器配置
 */
final class ValidatorTestSupport {

    private ValidatorTestSupport() {
    }

    static ValidateRuleFieldValidatorDto dto(String pattern, String msgTemplate) {
        ValidateRuleFieldValidatorDto dto = new ValidateRuleFieldValidatorDto();
        dto.setValidatorPattern(pattern);
        dto.setMsgTemplate(msgTemplate);
        return dto;
    }

    static ValidateRuleFieldValidatorDto dto(String pattern, String msgTemplate, String validatorFunction, String fieldName) {
        ValidateRuleFieldValidatorDto dto = dto(pattern, msgTemplate);
        dto.setValidatorFunction(validatorFunction);
        dto.setFieldName(fieldName);
        return dto;
    }

}
