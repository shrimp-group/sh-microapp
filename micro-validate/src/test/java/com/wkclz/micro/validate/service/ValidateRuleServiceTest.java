package com.wkclz.micro.validate.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.validate.bean.dto.ValidateRuleDto;
import com.wkclz.micro.validate.bean.entity.ValidateRule;
import com.wkclz.micro.validate.bean.entity.ValidateRuleField;
import com.wkclz.micro.validate.bean.entity.ValidateRuleFieldValidator;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldMapper;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldValidatorMapper;
import com.wkclz.micro.validate.mapper.ValidateRuleMapper;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 表单校验规则服务单元测试：分页、创建（编码生成/唯一性）、修改、级联删除
 */
@ExtendWith(MockitoExtension.class)
class ValidateRuleServiceTest {

    @Mock
    private ValidateRuleMapper mapper;
    @Mock
    private ValidateRuleFieldMapper validateRuleFieldMapper;
    @Mock
    private ValidateRuleFieldValidatorMapper validateRuleFieldValidatorMapper;
    @Mock
    private RedisIdGenerator redisIdGenerator;

    private ValidateRuleService ruleService;

    @BeforeEach
    void setUp() {
        ruleService = new ValidateRuleService();
        ReflectionTestUtils.setField(ruleService, "mapper", mapper);
        ReflectionTestUtils.setField(ruleService, "validateRuleFieldMapper", validateRuleFieldMapper);
        ReflectionTestUtils.setField(ruleService, "validateRuleFieldValidatorMapper", validateRuleFieldValidatorMapper);
        ReflectionTestUtils.setField(ruleService, "redisIdGenerator", redisIdGenerator);
    }

    @Test
    void customPageShouldReturnPageData() {
        Page<ValidateRuleDto> page = new Page<>(1, 10);
        page.add(new ValidateRuleDto());
        page.setTotal(1);
        when(mapper.getValidateRuleList(any(ValidateRuleDto.class))).thenReturn(page);

        PageData<ValidateRuleDto> result = ruleService.customPage(new ValidateRuleDto());

        assertEquals(1, result.getRecords().size());
    }

    @Test
    void createShouldGenerateCodeWhenBlank() {
        when(redisIdGenerator.generateIdWithPrefix("form_rule_")).thenReturn("form_rule_1");

        ValidateRule entity = new ValidateRule();
        entity.setFormRuleName("规则");

        ValidateRule result = ruleService.create(entity);

        assertEquals("form_rule_1", result.getFormRuleCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldPassDuplicateCheckAndKeepCode() {
        // 查到同 id 记录：视为本人数据，通过
        ValidateRule existed = new ValidateRule();
        existed.setId(5L);
        when(mapper.selectOneByEntity(any(ValidateRule.class))).thenReturn(existed);

        ValidateRule entity = new ValidateRule();
        entity.setId(5L);
        entity.setFormRuleCode("R1");
        ruleService.create(entity);

        assertEquals("R1", entity.getFormRuleCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldPassWhenCodeNotExisted() {
        // 自定义编码在库中不存在：唯一性校验直接通过
        when(mapper.selectOneByEntity(any(ValidateRule.class))).thenReturn(null);

        ValidateRule entity = new ValidateRule();
        entity.setFormRuleCode("R-new");
        ruleService.create(entity);

        assertEquals("R-new", entity.getFormRuleCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldThrowWhenCodeTaken() {
        ValidateRule existed = new ValidateRule();
        existed.setId(1L);
        when(mapper.selectOneByEntity(any(ValidateRule.class))).thenReturn(existed);

        ValidateRule entity = new ValidateRule();
        entity.setId(2L);
        entity.setFormRuleCode("R1");
        ValidationException ex = assertThrows(ValidationException.class, () -> ruleService.create(entity));
        assertEquals(ResultCode.RECORD_DUPLICATE.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidateRule entity = new ValidateRule();
        entity.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> ruleService.update(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldCopyNonNullAndSelectiveUpdate() {
        // entity 未设置 formRuleCode，唯一性校验跳过
        ValidateRule oldEntity = new ValidateRule();
        oldEntity.setId(1L);
        oldEntity.setFormRuleCode("R1");
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        ValidateRule entity = new ValidateRule();
        entity.setId(1L);
        entity.setFormRuleName("新名称");
        ValidateRule result = ruleService.update(entity);

        assertEquals("新名称", result.getFormRuleName());
        assertEquals("R1", result.getFormRuleCode());
        verify(mapper).updateByIdSelective(oldEntity);
    }

    @Test
    void customRemoveShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidateRule entity = new ValidateRule();
        entity.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> ruleService.customRemove(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void customRemoveShouldCascadeFieldsAndValidators() {
        ValidateRule entity = new ValidateRule();
        entity.setId(1L);
        entity.setFormRuleCode("R1");
        when(mapper.selectById(1L)).thenReturn(entity);

        ValidateRuleField field = new ValidateRuleField();
        field.setId(10L);
        when(validateRuleFieldMapper.selectByEntity(any(ValidateRuleField.class))).thenReturn(List.of(field));
        ValidateRuleFieldValidator validator = new ValidateRuleFieldValidator();
        validator.setId(20L);
        when(validateRuleFieldValidatorMapper.selectByEntity(any(ValidateRuleFieldValidator.class))).thenReturn(List.of(validator));
        when(mapper.deleteById(1L)).thenReturn(1);

        Integer removed = ruleService.customRemove(entity);

        assertEquals(1, removed);
        verify(validateRuleFieldMapper).deleteByIds(List.of(10L));
        verify(validateRuleFieldValidatorMapper).deleteByIds(List.of(20L));
    }

    @Test
    void customRemoveShouldSkipEmptyChildren() {
        ValidateRule entity = new ValidateRule();
        entity.setId(1L);
        entity.setFormRuleCode("R1");
        when(mapper.selectById(1L)).thenReturn(entity);
        when(validateRuleFieldMapper.selectByEntity(any(ValidateRuleField.class))).thenReturn(List.of());
        when(validateRuleFieldValidatorMapper.selectByEntity(any(ValidateRuleFieldValidator.class))).thenReturn(List.of());
        when(mapper.deleteById(1L)).thenReturn(1);

        ruleService.customRemove(entity);

        verify(validateRuleFieldMapper, never()).deleteByIds(anyList());
        verify(validateRuleFieldValidatorMapper, never()).deleteByIds(anyList());
    }

}
