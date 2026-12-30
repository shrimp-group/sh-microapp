package com.wkclz.micro.validate.mapper;

import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.bean.entity.ValidateRule;
import com.wkclz.micro.validate.bean.entity.ValidateRuleFieldValidator;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Description Create by sh-generator
 * @author shrimp
 * @table validate_rule_field_validator (表单校验规则-验证器) Mapper 接口，代码重新生成不覆盖
 */

@Mapper
public interface ValidateRuleFieldValidatorMapper extends BaseMapper<ValidateRuleFieldValidator> {

    List<ValidateRuleFieldValidatorDto> getValidateRuleFieldValidatorList(@Param("formRuleCode") String formRuleCode);


    List<ValidateRuleFieldValidatorDto> getValidateRuleFieldValidatorList4Check(ValidateRule entity);


    List<ValidateRuleFieldValidatorDto> get4Cache();


}

