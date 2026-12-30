package com.wkclz.micro.validate.service;

import com.wkclz.core.base.DbColumnEntity;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.validate.cache.ValidateRuleCache;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldMapper;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldValidatorMapper;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.bean.entity.ValidateRule;
import com.wkclz.micro.validate.bean.entity.ValidateRuleField;
import com.wkclz.micro.validate.bean.entity.ValidateRuleFieldValidator;
import com.wkclz.mybatis.service.BaseService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Description Create by sh-generator
 * @author shrimp
 * @table validate_rule_field_validator (表单校验规则-验证器) 单表服务类，代码重新生成不覆盖. 只建议完成单表的逻辑，或主表为 validate_rule_field_validator 的逻辑. 其他逻辑放 custom 中
 */

@Slf4j
@Service
public class ValidateRuleFieldValidatorService extends BaseService<ValidateRuleFieldValidator, ValidateRuleFieldValidatorMapper> {


    @Resource
    private ValidateRuleCache validateRuleCache;
    @Resource
    private ValidateRuleFieldMapper validateRuleFieldMapper;


    public List<ValidateRuleFieldValidatorDto> getValidateRuleFieldValidatorList(String formRuleCode) {
        return mapper.getValidateRuleFieldValidatorList(formRuleCode);
    }
    public List<ValidateRuleFieldValidatorDto> getValidateRuleFieldValidatorList4Check(String method, String uri) {
        ValidateRule rule = new ValidateRule();
        rule.setApiMethod(method);
        rule.setApiUri(uri);
        return mapper.getValidateRuleFieldValidatorList4Check(rule);
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer saveBatch(List<ValidateRuleFieldValidatorDto> validatorDtos) {
        log.info("字段及验证器批量保存, size={}", validatorDtos.size());
        List<ValidateRuleField> fields = fetchFields(validatorDtos);
        List<ValidateRuleFieldValidator> validators = fetchValidators(validatorDtos);

        int rt = 0;
        rt += saveFields(fields);
        rt += saveFieldValidators(validators);
        if (rt > 0) {
            validateRuleCache.clearCache();
        }
        return rt;
    }


    private static List<ValidateRuleField> fetchFields(List<ValidateRuleFieldValidatorDto> validatorDtos) {
        List<ValidateRuleField> fields = new ArrayList<>();
        Set<String> set = new HashSet<>();
        for (ValidateRuleFieldValidatorDto dto : validatorDtos) {
            String fieldCode = dto.getFieldCode();
            if (set.contains(fieldCode)) {
                continue;
            }
            ValidateRuleField field = new ValidateRuleField();
            field.setFormRuleCode(dto.getFormRuleCode());
            field.setFieldCode(dto.getFieldCode());
            field.setFieldName(dto.getFieldName());
            fields.add(field);
            set.add(fieldCode);
        }
        return fields;
    }

    private static List<ValidateRuleFieldValidator> fetchValidators(List<ValidateRuleFieldValidatorDto> validatorDtos) {
        List<ValidateRuleFieldValidator> validators = new ArrayList<>();
        Set<String> set = new HashSet<>();
        for (ValidateRuleFieldValidatorDto dto : validatorDtos) {
            ValidateRuleFieldValidator validator = new ValidateRuleFieldValidator();
            String hashKey = dto.getFormRuleCode() + ":" + dto.getFieldCode() + ":" + dto.getValidatorType();
            if (set.contains(hashKey)) {
                throw ValidationException.of("表单校验规则-验证器重复: {}", hashKey);
            }
            validator.setFormRuleCode(dto.getFormRuleCode());
            validator.setFieldCode(dto.getFieldCode());
            validator.setValidatorType(dto.getValidatorType());
            validator.setValidatorPattern(dto.getValidatorPattern());
            validator.setValidatorFunction(dto.getValidatorFunction());
            validator.setTemplateCode(dto.getTemplateCode());
            validator.setMsgTemplate(dto.getMsgTemplate());
            validators.add(validator);
            set.add(hashKey);
        }
        return validators;
    }


    private Integer saveFields(List<ValidateRuleField> fields) {
        if (CollectionUtils.isEmpty( fields)) {
            return 0;
        }

        String formRuleCode = fields.get(0).getFormRuleCode();
        ValidateRuleField field = new ValidateRuleField();
        field.setFormRuleCode(formRuleCode);
        List<ValidateRuleField> savedFields = validateRuleFieldMapper.selectByEntity(field);

        // 新增的 field
        List<String> oldFields = savedFields.stream().map(ValidateRuleField::getFieldCode).toList();
        List<ValidateRuleField> inserts = fields.stream().filter(t -> !oldFields.contains(t.getFieldCode())).toList();

        // 删除的 field
        List<String> newFields = fields.stream().map(ValidateRuleField::getFieldCode).toList();
        List<ValidateRuleField> deletes = savedFields.stream().filter(t -> !newFields.contains(t.getFieldCode())).toList();

        // 修改的 field
        List<ValidateRuleField> updates = new ArrayList<>();
        for (ValidateRuleField f : fields) {
            for (ValidateRuleField s : savedFields) {
                if (f.getFieldCode().equals(s.getFieldCode())) {
                    boolean modify = false;

                    if (!Objects.equals(f.getSort(), s.getSort())) {
                        modify = true;
                        s.setSort(f.getSort());
                    }
                    if (!Objects.equals(f.getFieldName(), s.getFieldName())) {
                        modify = true;
                        s.setFieldName(f.getFieldName());
                    }
                    if (modify) {
                        updates.add(s);
                    }
                }
            }
        }

        int rt = 0;
        if (CollectionUtils.isNotEmpty(inserts)) {
            rt += validateRuleFieldMapper.insertBatch(inserts);
        }
        if (CollectionUtils.isNotEmpty(deletes)) {
            List<Long> ids = deletes.stream().map(DbColumnEntity::getId).toList();
            rt += validateRuleFieldMapper.deleteByIds(ids);
        }
        if (CollectionUtils.isNotEmpty(updates)) {
            for (ValidateRuleField update : updates) {
                rt += validateRuleFieldMapper.updateByIdSelective(update);
            }
        }
        return rt;
    }


    private Integer saveFieldValidators(List<ValidateRuleFieldValidator> validators) {
        if (CollectionUtils.isEmpty( validators)) {
            return 0;
        }

        String formRuleCode = validators.get(0).getFormRuleCode();
        ValidateRuleFieldValidator validator = new ValidateRuleFieldValidator();
        validator.setFormRuleCode(formRuleCode);
        List<ValidateRuleFieldValidator> savedFields = mapper.selectByEntity(validator);

        // 新增的 field
        List<String> oldValidators = savedFields.stream().map(t->t.getFieldCode() + ":" + t.getValidatorType()).toList();
        List<ValidateRuleFieldValidator> inserts = validators.stream().filter(t -> !oldValidators.contains(t.getFieldCode() + ":" + t.getValidatorType())).toList();

        // 删除的 field
        List<String> newoldValidators = validators.stream().map(t->t.getFieldCode() + ":" + t.getValidatorType()).toList();
        List<ValidateRuleFieldValidator> deletes = savedFields.stream().filter(t -> !newoldValidators.contains(t.getFieldCode() + ":" + t.getValidatorType())).toList();

        // 修改的 field
        List<ValidateRuleFieldValidator> updates = new ArrayList<>();
        for (ValidateRuleFieldValidator v : validators) {
            for (ValidateRuleFieldValidator s : savedFields) {
                String key1 = v.getFieldCode() + ":" + v.getValidatorType();
                String key2 = s.getFieldCode() + ":" + s.getValidatorType();
                if (key1.equals(key2)) {
                    boolean modify = false;

                    if (!Objects.equals(v.getSort(), s.getSort())) {
                        modify = true;
                        s.setSort(v.getSort());
                    }
                    if (!Objects.equals(v.getValidatorPattern(), s.getValidatorPattern())) {
                        modify = true;
                        s.setValidatorPattern(v.getValidatorPattern());
                    }
                    if (!Objects.equals(v.getValidatorFunction(), s.getValidatorFunction())) {
                        modify = true;
                        s.setValidatorFunction(v.getValidatorFunction());
                    }

                    if (!Objects.equals(v.getTemplateCode(), s.getTemplateCode())) {
                        modify = true;
                        s.setTemplateCode(v.getTemplateCode());
                    }
                    if (!Objects.equals(v.getMsgTemplate(), s.getMsgTemplate())) {
                        modify = true;
                        s.setMsgTemplate(v.getMsgTemplate());
                    }
                    if (modify) {
                        updates.add(s);
                    }
                }
            }
        }

        int rt = 0;
        if (CollectionUtils.isNotEmpty(inserts)) {
            rt += mapper.insertBatch(inserts);
        }
        if (CollectionUtils.isNotEmpty(deletes)) {
            List<Long> ids = deletes.stream().map(DbColumnEntity::getId).toList();
            rt += mapper.deleteByIds(ids);
        }
        if (CollectionUtils.isNotEmpty(updates)) {
            for (ValidateRuleFieldValidator update : updates) {
                rt += mapper.updateByIdSelective(update);
            }
        }
        return rt;
    }
}

