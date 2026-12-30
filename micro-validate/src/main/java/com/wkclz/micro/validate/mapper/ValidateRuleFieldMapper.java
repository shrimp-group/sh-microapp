package com.wkclz.micro.validate.mapper;

import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldDto;
import com.wkclz.micro.validate.bean.entity.ValidateRuleField;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * Description Create by sh-generator
 * @author shrimp
 * @table validate_rule_field (表单校验规则-校验项) Mapper 接口，代码重新生成不覆盖
 */

@Mapper
public interface ValidateRuleFieldMapper extends BaseMapper<ValidateRuleField> {

    List<ValidateRuleFieldDto> get4Cache();

}

