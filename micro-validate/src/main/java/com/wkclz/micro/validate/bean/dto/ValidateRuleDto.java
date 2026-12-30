package com.wkclz.micro.validate.bean.dto;

import com.wkclz.micro.validate.bean.entity.ValidateRule;
import com.wkclz.tool.utils.BeanUtil;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table validate_rule (表单校验规则) 数据库实例扩展，代码重新生成不覆盖
 */

@Data
@EqualsAndHashCode(callSuper = false)
public class ValidateRuleDto extends ValidateRule {

    // 规则数量
    private Integer itemCount;

    private List<ValidateRuleFieldDto> fields;

    /**
     * entity 转 Dto
     * @param source
     * @return
     */
    public static ValidateRuleDto copy(ValidateRule source) {
        return BeanUtil.cp(source, ValidateRuleDto.class);
    }
}
