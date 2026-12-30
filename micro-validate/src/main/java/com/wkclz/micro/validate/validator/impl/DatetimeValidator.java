package com.wkclz.micro.validate.validator.impl;

import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.validator.IValidator;
import org.apache.commons.lang3.StringUtils;

import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 日期时间验证器 (yyyy-MM-dd HH:mm:ss)
 */
public class DatetimeValidator implements IValidator {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public String validate(String value, ValidateRuleFieldValidatorDto validator) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            FORMATTER.parse(value);
        } catch (DateTimeParseException e) {
            return validator.getMsgTemplate();
        }
        return null;
    }

}
