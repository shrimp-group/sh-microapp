package com.wkclz.micro.validate.mapper;

import com.wkclz.micro.validate.bean.dto.ValidateRuleDto;
import com.wkclz.mybatis.mapper.BaseMapper;
import com.wkclz.micro.validate.bean.entity.ValidateRule;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * Description Create by sh-generator
 * @author shrimp
 * @table validate_rule (表单校验规则) Mapper 接口，代码重新生成不覆盖
 */

@Mapper
public interface ValidateRuleMapper extends BaseMapper<ValidateRule> {

    List<ValidateRuleDto> getValidateRuleList(ValidateRuleDto dto);

    List<ValidateRuleDto> get4Cache();

}

