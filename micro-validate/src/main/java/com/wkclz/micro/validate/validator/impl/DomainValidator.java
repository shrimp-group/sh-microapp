package com.wkclz.micro.validate.validator.impl;

import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.validator.IValidator;
import com.wkclz.tool.tools.RegularTool;
import org.apache.commons.lang3.StringUtils;

/**
 * 域名验证器
 */
public class DomainValidator implements IValidator {

    @Override
    public String validate(String value, ValidateRuleFieldValidatorDto validator) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        if (!RegularTool.isDomain(value)) {
            return validator.getMsgTemplate();
        }
        return null;
    }

}
