package com.wkclz.micro.validate.bean.dto;

import com.wkclz.micro.validate.bean.entity.ValidateRuleFieldValidator;
import com.wkclz.tool.utils.BeanUtil;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description Create by sh-generator
 * @author shrimp
 * @table ValidateRuleFieldValidator () 数据库实例扩展，代码重新生成不覆盖
 */

@Data
@EqualsAndHashCode(callSuper = false)
public class ValidateRuleFieldValidatorDto extends ValidateRuleFieldValidator {

    private String fieldName;

    /**
     * entity 转 Dto
     * @param source
     * @return
     */
    public static ValidateRuleFieldValidatorDto copy(ValidateRuleFieldValidator source) {
        return BeanUtil.cp(source, ValidateRuleFieldValidatorDto.class);
    }
}
