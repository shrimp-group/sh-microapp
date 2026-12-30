package com.wkclz.micro.validate.bean.dto;

import com.wkclz.micro.validate.bean.entity.ValidateRuleValidatorTemplate;
import com.wkclz.tool.utils.BeanUtil;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description Create by sh-generator
 * @author shrimp
 * @table ValidateRuleValidatorTemplate () 数据库实例扩展，代码重新生成不覆盖
 */

@Data
@EqualsAndHashCode(callSuper = false)
public class ValidateRuleValidatorTemplateDto extends ValidateRuleValidatorTemplate {

    /**
     * entity 转 Dto
     * @param source
     * @return
     */
    public static ValidateRuleValidatorTemplateDto copy(ValidateRuleValidatorTemplate source) {
        return BeanUtil.cp(source, ValidateRuleValidatorTemplateDto.class);
    }
}
