package com.wkclz.micro.validate.service;

import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.UserException;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldMapper;
import com.wkclz.micro.validate.bean.entity.ValidateRuleField;
import com.wkclz.mybatis.service.BaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Description Create by sh-generator
 * @author shrimp
 * @table validate_rule_field (表单校验规则-校验项) 单表服务类，代码重新生成不覆盖. 只建议完成单表的逻辑，或主表为 validate_rule_field 的逻辑. 其他逻辑放 custom 中
 */

@Slf4j
@Service
public class ValidateRuleFieldService extends BaseService<ValidateRuleField, ValidateRuleFieldMapper> {


    public ValidateRuleField create(ValidateRuleField entity) {
        log.info("表单校验项创建, entity={}", entity);
        duplicateCheck(entity);
        mapper.insert(entity);
        return entity;
    }

    public ValidateRuleField update(ValidateRuleField entity) {
        log.info("表单校验项修改, entity={}", entity);
        duplicateCheck(entity);
        ValidateRuleField oldEntity = selectById(entity.getId());
        if (oldEntity == null) {
            throw ValidationException.of(ResultCode.RECORD_NOT_EXIST);
        }
        ValidateRuleField.copyIfNotNull(entity, oldEntity);
        updateByIdSelective(oldEntity);
        return oldEntity;
    }

    public ValidateRuleField save(ValidateRuleField entity) {
        return entity.getId() == null ? create(entity) : update(entity);
    }

    public ValidateRuleField remove(ValidateRuleField entity) {
        log.info("表单校验项删除, entity={}", entity);
        ValidateRuleField oldEntity = selectById(entity.getId());
        if (oldEntity == null) {
            throw ValidationException.of(ResultCode.RECORD_NOT_EXIST);
        }
        deleteById(oldEntity);
        return oldEntity;
    }

    private void duplicateCheck(ValidateRuleField entity) {
        // 唯一条件为空，直接通过
        if (true) {
            return;
        }

        // 唯一条件不为空，请设置唯一条件
        ValidateRuleField param = new ValidateRuleField();
        // 唯一条件
        param = selectOneByEntity(param);
        if (param == null) {
            return;
        }
        if (param.getId().equals(entity.getId())) {
            return;
        }
        // 查到有值，为新增或 id 不一样场景，为数据重复
        throw UserException.of(ResultCode.RECORD_DUPLICATE);
    }

}

