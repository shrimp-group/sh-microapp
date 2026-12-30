package com.wkclz.micro.validate.bean.dto;

import com.wkclz.micro.validate.bean.entity.ValidateRuleField;
import com.wkclz.tool.utils.BeanUtil;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * Description Create by sh-generator
 * @author shrimp
 * @table ValidateRuleField () 数据库实例扩展，代码重新生成不覆盖
 */

@Data
@EqualsAndHashCode(callSuper = false)
public class ValidateRuleFieldDto extends ValidateRuleField {

    private List<ValidateRuleFieldValidatorDto> validators;

    /**
     * entity 转 Dto
     * @param source
     * @return
     */
    public static ValidateRuleFieldDto copy(ValidateRuleField source) {
        return BeanUtil.cp(source, ValidateRuleFieldDto.class);
    }
}
