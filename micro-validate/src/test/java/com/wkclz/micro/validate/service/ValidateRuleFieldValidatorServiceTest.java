package com.wkclz.micro.validate.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.bean.entity.ValidateRule;
import com.wkclz.micro.validate.bean.entity.ValidateRuleField;
import com.wkclz.micro.validate.bean.entity.ValidateRuleFieldValidator;
import com.wkclz.micro.validate.cache.ValidateRuleCache;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldMapper;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldValidatorMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 表单校验规则验证器服务单元测试：
 * 清单查询、批量保存 diff（字段/验证器的新增、删除、修改）、重复验证器拦截、缓存刷新条件
 */
@ExtendWith(MockitoExtension.class)
class ValidateRuleFieldValidatorServiceTest {

    @Mock
    private ValidateRuleFieldValidatorMapper mapper;
    @Mock
    private ValidateRuleFieldMapper validateRuleFieldMapper;
    @Mock
    private ValidateRuleCache validateRuleCache;

    private ValidateRuleFieldValidatorService validatorService;

    @BeforeEach
    void setUp() {
        validatorService = new ValidateRuleFieldValidatorService();
        ReflectionTestUtils.setField(validatorService, "mapper", mapper);
        ReflectionTestUtils.setField(validatorService, "validateRuleFieldMapper", validateRuleFieldMapper);
        ReflectionTestUtils.setField(validatorService, "validateRuleCache", validateRuleCache);
    }

    private ValidateRuleFieldValidatorDto dto(String formRuleCode, String fieldCode, String validatorType) {
        ValidateRuleFieldValidatorDto dto = new ValidateRuleFieldValidatorDto();
        dto.setFormRuleCode(formRuleCode);
        dto.setFieldCode(fieldCode);
        dto.setValidatorType(validatorType);
        return dto;
    }

    @Test
    void getValidateRuleFieldValidatorListShouldDelegate() {
        List<ValidateRuleFieldValidatorDto> list = List.of(dto("R1", "$.name", "REQUIRED"));
        when(mapper.getValidateRuleFieldValidatorList("R1")).thenReturn(list);

        assertEquals(list, validatorService.getValidateRuleFieldValidatorList("R1"));
    }

    @Test
    void getValidateRuleFieldValidatorList4CheckShouldPassMethodAndUri() {
        List<ValidateRuleFieldValidatorDto> list = List.of(dto("R1", "$.name", "REQUIRED"));
        when(mapper.getValidateRuleFieldValidatorList4Check(any(ValidateRule.class))).thenReturn(list);

        List<ValidateRuleFieldValidatorDto> result = validatorService.getValidateRuleFieldValidatorList4Check("POST", "/save");

        assertEquals(list, result);
        ArgumentCaptor<ValidateRule> captor = ArgumentCaptor.forClass(ValidateRule.class);
        verify(mapper).getValidateRuleFieldValidatorList4Check(captor.capture());
        assertEquals("POST", captor.getValue().getApiMethod());
        assertEquals("/save", captor.getValue().getApiUri());
    }

    @Test
    void saveBatchShouldReturnZeroAndSkipCacheForEmptyInput() {
        assertEquals(0, validatorService.saveBatch(List.of()));
        verify(validateRuleCache, never()).clearCache();
    }

    @Test
    void saveBatchShouldThrowOnDuplicateValidator() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> validatorService.saveBatch(List.of(
                        dto("R1", "$.name", "REQUIRED"),
                        dto("R1", "$.name", "REQUIRED"))));
        assertTrue(ex.getMessage().contains("表单校验规则-验证器重复"));
    }

    @Test
    void saveBatchShouldDiffFieldsAndValidators() {
        // 新入参：F1 字段 REQUIRED+TEMPLATE 两个验证器，F2 字段 REQUIRED 一个验证器
        ValidateRuleFieldValidatorDto f1Required = dto("R1", "F1", "REQUIRED");
        f1Required.setSort(1);
        f1Required.setValidatorPattern("p-new");
        f1Required.setValidatorFunction("f-new");
        f1Required.setTemplateCode("t-new");
        f1Required.setMsgTemplate("m-new");
        ValidateRuleFieldValidatorDto f1Template = dto("R1", "F1", "TEMPLATE");
        ValidateRuleFieldValidatorDto f2Required = dto("R1", "F2", "REQUIRED");
        f2Required.setFieldName("F2 字段");

        // 已保存字段：F1（sort/名称不同 → 修改）、F9（不再使用 → 删除）
        ValidateRuleField savedFieldF1 = new ValidateRuleField();
        savedFieldF1.setId(1L);
        savedFieldF1.setFieldCode("F1");
        savedFieldF1.setSort(99);
        savedFieldF1.setFieldName("F1 旧");
        ValidateRuleField savedFieldF9 = new ValidateRuleField();
        savedFieldF9.setId(9L);
        savedFieldF9.setFieldCode("F9");
        when(validateRuleFieldMapper.selectByEntity(any(ValidateRuleField.class)))
                .thenReturn(List.of(savedFieldF1, savedFieldF9));
        when(validateRuleFieldMapper.insertBatch(anyList())).thenReturn(1);
        when(validateRuleFieldMapper.deleteByIds(anyList())).thenReturn(1);
        when(validateRuleFieldMapper.updateByIdSelective(any(ValidateRuleField.class))).thenReturn(1);

        // 已保存验证器：F1:REQUIRED（属性不同 → 修改）、F1:EXPIRED（不再使用 → 删除）
        ValidateRuleFieldValidator savedValidator = new ValidateRuleFieldValidator();
        savedValidator.setId(10L);
        savedValidator.setFieldCode("F1");
        savedValidator.setValidatorType("REQUIRED");
        savedValidator.setSort(99);
        savedValidator.setValidatorPattern("p-old");
        savedValidator.setValidatorFunction("f-old");
        savedValidator.setTemplateCode("t-old");
        savedValidator.setMsgTemplate("m-old");
        ValidateRuleFieldValidator expiredValidator = new ValidateRuleFieldValidator();
        expiredValidator.setId(11L);
        expiredValidator.setFieldCode("F1");
        expiredValidator.setValidatorType("EXPIRED");
        when(mapper.selectByEntity(any(ValidateRuleFieldValidator.class))).thenReturn(List.of(savedValidator, expiredValidator));
        when(mapper.deleteByIds(anyList())).thenReturn(1);
        when(mapper.updateByIdSelective(any(ValidateRuleFieldValidator.class))).thenReturn(1);

        Integer rt = validatorService.saveBatch(List.of(f1Required, f1Template, f2Required));

        assertTrue(rt > 0);
        verify(validateRuleCache).clearCache();
        verify(validateRuleFieldMapper).insertBatch(anyList());
        verify(validateRuleFieldMapper).deleteByIds(List.of(9L));
        verify(validateRuleFieldMapper).updateByIdSelective(savedFieldF1);
        assertEquals("p-new", savedValidator.getValidatorPattern());
        verify(mapper).insertBatch(anyList());
        verify(mapper).deleteByIds(List.of(11L));
        verify(mapper).updateByIdSelective(savedValidator);
    }

    @Test
    void saveBatchShouldSkipCacheWhenNothingChanged() {
        ValidateRuleFieldValidatorDto unchanged = dto("R1", "F1", "REQUIRED");
        unchanged.setSort(1);
        unchanged.setValidatorPattern("p");
        unchanged.setValidatorFunction("f");
        unchanged.setTemplateCode("t");
        unchanged.setMsgTemplate("m");

        ValidateRuleField savedField = new ValidateRuleField();
        savedField.setId(1L);
        savedField.setFieldCode("F1");
        savedField.setSort(1);
        savedField.setFieldName(unchanged.getFieldName());
        when(validateRuleFieldMapper.selectByEntity(any(ValidateRuleField.class))).thenReturn(List.of(savedField));

        ValidateRuleFieldValidator savedValidator = new ValidateRuleFieldValidator();
        savedValidator.setId(10L);
        savedValidator.setFieldCode("F1");
        savedValidator.setValidatorType("REQUIRED");
        savedValidator.setSort(1);
        savedValidator.setValidatorPattern("p");
        savedValidator.setValidatorFunction("f");
        savedValidator.setTemplateCode("t");
        savedValidator.setMsgTemplate("m");
        when(mapper.selectByEntity(any(ValidateRuleFieldValidator.class))).thenReturn(List.of(savedValidator));

        assertEquals(0, validatorService.saveBatch(List.of(unchanged)));
        verify(validateRuleCache, never()).clearCache();
        verify(validateRuleFieldMapper, never()).insertBatch(anyList());
    }

}
