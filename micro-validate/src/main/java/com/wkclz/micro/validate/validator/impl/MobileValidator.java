package com.wkclz.micro.validate.validator.impl;

import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.validator.IValidator;
import com.wkclz.tool.tools.RegularTool;
import org.apache.commons.lang3.StringUtils;

/**
 * 手机号验证器
 */
public class MobileValidator implements IValidator {


    @Override
    public String validate(String value, ValidateRuleFieldValidatorDto validator) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        if (!RegularTool.isMobile(value)) {
            return validator.getMsgTemplate();
        }
        return null;
    }

}
