package com.wkclz.micro.validate.mapper;

import com.wkclz.micro.validate.bean.entity.ValidateRuleValidatorTemplate;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * Description Create by sh-generator
 * @author shrimp
 * @table validate_validator_template (表单校验规则-模板) Mapper 接口，代码重新生成不覆盖
 */

@Mapper
public interface ValidateRuleValidatorTemplateMapper extends BaseMapper<ValidateRuleValidatorTemplate> {

    List<ValidateRuleValidatorTemplate> getValidatorTemplateList(ValidateRuleValidatorTemplate entity);


}

