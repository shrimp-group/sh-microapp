package com.wkclz.micro.form.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.dto.MdmFormRuleDto;
import com.wkclz.micro.form.bean.entity.MdmFormRule;
import com.wkclz.micro.form.bean.entity.MdmFormRuleField;
import com.wkclz.micro.form.bean.entity.MdmFormRuleFieldValidator;
import com.wkclz.micro.form.mapper.MdmFormRuleFieldMapper;
import com.wkclz.micro.form.mapper.MdmFormRuleFieldValidatorMapper;
import com.wkclz.micro.form.mapper.MdmFormRuleMapper;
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
class MdmFormRuleServiceTest {

    @Mock
    private MdmFormRuleMapper mapper;
    @Mock
    private MdmFormRuleFieldMapper mdmFormRuleFieldMapper;
    @Mock
    private MdmFormRuleFieldValidatorMapper mdmFormRuleFieldValidatorMapper;
    @Mock
    private RedisIdGenerator redisIdGenerator;

    private MdmFormRuleService ruleService;

    @BeforeEach
    void setUp() {
        ruleService = new MdmFormRuleService();
        ReflectionTestUtils.setField(ruleService, "mapper", mapper);
        ReflectionTestUtils.setField(ruleService, "mdmFormRuleFieldMapper", mdmFormRuleFieldMapper);
        ReflectionTestUtils.setField(ruleService, "mdmFormRuleFieldValidatorMapper", mdmFormRuleFieldValidatorMapper);
        ReflectionTestUtils.setField(ruleService, "redisIdGenerator", redisIdGenerator);
    }

    @Test
    void customPageShouldReturnPageData() {
        Page<MdmFormRuleDto> page = new Page<>(1, 10);
        page.add(new MdmFormRuleDto());
        page.setTotal(1);
        when(mapper.getFormRuleList(any(MdmFormRuleDto.class))).thenReturn(page);

        PageData<MdmFormRuleDto> result = ruleService.customPage(new MdmFormRuleDto());

        assertEquals(1, result.getRecords().size());
    }

    @Test
    void createShouldGenerateCodeWhenBlank() {
        when(redisIdGenerator.generateIdWithPrefix("form_rule_")).thenReturn("form_rule_1");

        MdmFormRule entity = new MdmFormRule();
        entity.setFormRuleName("规则");

        MdmFormRule result = ruleService.create(entity);

        assertEquals("form_rule_1", result.getFormRuleCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldPassDuplicateCheckAndKeepCode() {
        // 查到同 id 记录：视为本人数据，通过
        MdmFormRule existed = new MdmFormRule();
        existed.setId(5L);
        when(mapper.selectOneByEntity(any(MdmFormRule.class))).thenReturn(existed);

        MdmFormRule entity = new MdmFormRule();
        entity.setId(5L);
        entity.setFormRuleCode("R1");
        ruleService.create(entity);

        assertEquals("R1", entity.getFormRuleCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldThrowWhenCodeTaken() {
        MdmFormRule existed = new MdmFormRule();
        existed.setId(1L);
        when(mapper.selectOneByEntity(any(MdmFormRule.class))).thenReturn(existed);

        MdmFormRule entity = new MdmFormRule();
        entity.setId(2L);
        entity.setFormRuleCode("R1");
        ValidationException ex = assertThrows(ValidationException.class, () -> ruleService.create(entity));
        assertEquals(ResultCode.RECORD_DUPLICATE.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        MdmFormRule entity = new MdmFormRule();
        entity.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> ruleService.update(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldCopyNonNullAndSelectiveUpdate() {
        // entity 未设置 formRuleCode，唯一性校验跳过
        MdmFormRule oldEntity = new MdmFormRule();
        oldEntity.setId(1L);
        oldEntity.setFormRuleCode("R1");
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        MdmFormRule entity = new MdmFormRule();
        entity.setId(1L);
        entity.setFormRuleName("新名称");
        MdmFormRule result = ruleService.update(entity);

        assertEquals("新名称", result.getFormRuleName());
        assertEquals("R1", result.getFormRuleCode());
        verify(mapper).updateByIdSelective(oldEntity);
    }

    @Test
    void customRemoveShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        MdmFormRule entity = new MdmFormRule();
        entity.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> ruleService.customRemove(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void customRemoveShouldCascadeFieldsAndValidators() {
        MdmFormRule entity = new MdmFormRule();
        entity.setId(1L);
        entity.setFormRuleCode("R1");
        when(mapper.selectById(1L)).thenReturn(entity);

        MdmFormRuleField field = new MdmFormRuleField();
        field.setId(10L);
        when(mdmFormRuleFieldMapper.selectByEntity(any(MdmFormRuleField.class))).thenReturn(List.of(field));
        MdmFormRuleFieldValidator validator = new MdmFormRuleFieldValidator();
        validator.setId(20L);
        when(mdmFormRuleFieldValidatorMapper.selectByEntity(any(MdmFormRuleFieldValidator.class))).thenReturn(List.of(validator));
        when(mapper.deleteById(1L)).thenReturn(1);

        Integer removed = ruleService.customRemove(entity);

        assertEquals(1, removed);
        verify(mdmFormRuleFieldMapper).deleteByIds(List.of(10L));
        verify(mdmFormRuleFieldValidatorMapper).deleteByIds(List.of(20L));
    }

    @Test
    void customRemoveShouldSkipEmptyChildren() {
        MdmFormRule entity = new MdmFormRule();
        entity.setId(1L);
        entity.setFormRuleCode("R1");
        when(mapper.selectById(1L)).thenReturn(entity);
        when(mdmFormRuleFieldMapper.selectByEntity(any(MdmFormRuleField.class))).thenReturn(List.of());
        when(mdmFormRuleFieldValidatorMapper.selectByEntity(any(MdmFormRuleFieldValidator.class))).thenReturn(List.of());
        when(mapper.deleteById(1L)).thenReturn(1);

        ruleService.customRemove(entity);

        verify(mdmFormRuleFieldMapper, never()).deleteByIds(anyList());
        verify(mdmFormRuleFieldValidatorMapper, never()).deleteByIds(anyList());
    }

}
