package com.wkclz.micro.validate.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.UserException;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.validate.cache.ValidateRuleCache;
import com.wkclz.micro.validate.mapper.ValidateRuleValidatorTemplateMapper;
import com.wkclz.micro.validate.bean.entity.ValidateRuleValidatorTemplate;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import lombok.extern.slf4j.Slf4j;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

/**
 * Description Create by sh-generator
 * @author shrimp
 * @table validate_validator_template (表单校验规则-模板) 单表服务类，代码重新生成不覆盖. 只建议完成单表的逻辑，或主表为 validate_validator_template 的逻辑. 其他逻辑放 custom 中
 */

@Slf4j
@Service
public class ValidateRuleValidatorTemplateService extends BaseService<ValidateRuleValidatorTemplate, ValidateRuleValidatorTemplateMapper> {

    @Resource
    private ValidateRuleCache validateRuleCache;

    public PageData<ValidateRuleValidatorTemplate> getValidatorTemplatePage(ValidateRuleValidatorTemplate entity) {
        return PageQuery.page(entity, mapper::getValidatorTemplateList);
    }


    public ValidateRuleValidatorTemplate create(ValidateRuleValidatorTemplate entity) {
        log.info("表单校验规则模板创建, entity={}", entity);
        duplicateCheck(entity);
        mapper.insert(entity);
        validateRuleCache.clearCache();
        return entity;
    }

    public ValidateRuleValidatorTemplate update(ValidateRuleValidatorTemplate entity) {
        log.info("表单校验规则模板修改, entity={}", entity);
        duplicateCheck(entity);
        ValidateRuleValidatorTemplate oldEntity = selectById(entity.getId());
        if (oldEntity == null) {
            throw ValidationException.of(ResultCode.RECORD_NOT_EXIST);
        }
        ValidateRuleValidatorTemplate.copyIfNotNull(entity, oldEntity);
        updateByIdSelective(oldEntity);
        validateRuleCache.clearCache();
        return oldEntity;
    }


    public ValidateRuleValidatorTemplate remove(ValidateRuleValidatorTemplate entity) {
        log.info("表单校验规则模板删除, entity={}", entity);
        ValidateRuleValidatorTemplate oldEntity = selectById(entity.getId());
        if (oldEntity == null) {
            throw ValidationException.of(ResultCode.RECORD_NOT_EXIST);
        }
        deleteById(oldEntity);
        validateRuleCache.clearCache();
        return oldEntity;
    }

    private void duplicateCheck(ValidateRuleValidatorTemplate entity) {
        // 唯一条件为空，直接通过
        if (true) {
            return;
        }

        // 唯一条件不为空，请设置唯一条件
        ValidateRuleValidatorTemplate param = new ValidateRuleValidatorTemplate();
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

