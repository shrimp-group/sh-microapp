package com.wkclz.micro.validate.service;

import com.wkclz.core.base.DbColumnEntity;
import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldMapper;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldValidatorMapper;
import com.wkclz.micro.validate.mapper.ValidateRuleMapper;
import com.wkclz.micro.validate.bean.dto.ValidateRuleDto;
import com.wkclz.micro.validate.bean.entity.ValidateRule;
import com.wkclz.micro.validate.bean.entity.ValidateRuleField;
import com.wkclz.micro.validate.bean.entity.ValidateRuleFieldValidator;
import com.wkclz.mybatis.helper.PageQuery;
import com.wkclz.mybatis.service.BaseService;
import com.wkclz.redis.helper.RedisIdGenerator;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;


/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table validate_rule (表单校验规则) 单表服务类，代码重新生成不覆盖. 只建议完成单表的逻辑，或主表为 validate_rule 的逻辑. 其他逻辑放 custom 中
 */

@Slf4j
@Service
public class ValidateRuleService extends BaseService<ValidateRule, ValidateRuleMapper> {

    @Resource
    private RedisIdGenerator redisIdGenerator;
    @Resource
    private ValidateRuleFieldMapper validateRuleFieldMapper;
    @Resource
    private ValidateRuleFieldValidatorMapper validateRuleFieldValidatorMapper;

    public PageData<ValidateRuleDto> customPage(ValidateRuleDto dto) {
        return PageQuery.page(dto, mapper::getValidateRuleList);
    }

    public ValidateRule create(ValidateRule entity) {
        log.info("表单校验规则创建, entity={}", entity);
        duplicateCheck(entity);
        if (StringUtils.isBlank(entity.getFormRuleCode())) {
            entity.setFormRuleCode(redisIdGenerator.generateIdWithPrefix("form_rule_"));
        }
        mapper.insert(entity);
        return entity;
    }

    public ValidateRule update(ValidateRule entity) {
        log.info("表单校验规则修改, entity={}", entity);
        duplicateCheck(entity);
        ValidateRule oldEntity = selectById(entity.getId());
        if (oldEntity == null) {
            throw ValidationException.of(ResultCode.RECORD_NOT_EXIST);
        }
        ValidateRule.copyIfNotNull(entity, oldEntity);
        updateByIdSelective(oldEntity);
        return oldEntity;
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer customRemove(ValidateRule entity) {
        log.info("表单校验规则删除, entity={}", entity);
        entity = selectById(entity.getId());
        if (entity == null) {
            throw ValidationException.of(ResultCode.RECORD_NOT_EXIST);
        }
        // check
        ValidateRuleField field = new ValidateRuleField();
        field.setFormRuleCode(entity.getFormRuleCode());
        List<ValidateRuleField> fields = validateRuleFieldMapper.selectByEntity(field);
        if (CollectionUtils.isNotEmpty(fields)) {
            List<Long> ids = fields.stream().map(DbColumnEntity::getId).toList();
            validateRuleFieldMapper.deleteByIds(ids);
        }
        // check
        ValidateRuleFieldValidator fieldValidator = new ValidateRuleFieldValidator();
        fieldValidator.setFormRuleCode(entity.getFormRuleCode());
        List<ValidateRuleFieldValidator> fieldValidators = validateRuleFieldValidatorMapper.selectByEntity(fieldValidator);
        if (CollectionUtils.isNotEmpty(fieldValidators)) {
            List<Long> ids = fieldValidators.stream().map(DbColumnEntity::getId).toList();
            validateRuleFieldValidatorMapper.deleteByIds(ids);
        }
        return mapper.deleteById(entity.getId());
    }

    private void duplicateCheck(ValidateRule entity) {
        // 唯一条件为空，直接通过
        if (StringUtils.isBlank(entity.getFormRuleCode())) {
            return;
        }
        
        // 唯一条件不为空，请设置唯一条件
        ValidateRule param = new ValidateRule();
        param.setFormRuleCode(entity.getFormRuleCode());
        // 唯一条件
        param = selectOneByEntity(param);
        if (param == null) {
            return;
        }
        if (param.getId().equals(entity.getId())) {
            return;
        }
        // 查到有值，为新增或 id 不一样场景，为数据重复
        throw ValidationException.of(ResultCode.RECORD_DUPLICATE);
    }


}

