package com.wkclz.micro.validate.validator.impl;

import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.validator.IValidator;
import org.apache.commons.lang3.StringUtils;

/**
 * 必填验证器
 */
public class RequiredValidator implements IValidator {

    @Override
    public String validate(String value, ValidateRuleFieldValidatorDto validator) {
        if (StringUtils.isBlank(value)) {
            return "该字段为必填项";
        }
        return null;
    }

}
