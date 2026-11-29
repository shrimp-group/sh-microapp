package com.wkclz.micro.form.validator.impl;

import com.wkclz.micro.form.bean.dto.MdmFormRuleFieldValidatorDto;

/**
 * 验证器测试支撑：构造验证器配置
 */
final class ValidatorTestSupport {

    private ValidatorTestSupport() {
    }

    static MdmFormRuleFieldValidatorDto dto(String pattern, String msgTemplate) {
        MdmFormRuleFieldValidatorDto dto = new MdmFormRuleFieldValidatorDto();
        dto.setValidatorPattern(pattern);
        dto.setMsgTemplate(msgTemplate);
        return dto;
    }

    static MdmFormRuleFieldValidatorDto dto(String pattern, String msgTemplate, String validatorFunction, String fieldName) {
        MdmFormRuleFieldValidatorDto dto = dto(pattern, msgTemplate);
        dto.setValidatorFunction(validatorFunction);
        dto.setFieldName(fieldName);
        return dto;
    }

}
