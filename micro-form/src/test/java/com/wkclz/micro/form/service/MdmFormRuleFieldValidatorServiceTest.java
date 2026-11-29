package com.wkclz.micro.form.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.dto.MdmFormRuleFieldValidatorDto;
import com.wkclz.micro.form.bean.entity.MdmFormRule;
import com.wkclz.micro.form.bean.entity.MdmFormRuleField;
import com.wkclz.micro.form.bean.entity.MdmFormRuleFieldValidator;
import com.wkclz.micro.form.cache.FormRuleCache;
import com.wkclz.micro.form.mapper.MdmFormRuleFieldMapper;
import com.wkclz.micro.form.mapper.MdmFormRuleFieldValidatorMapper;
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
class MdmFormRuleFieldValidatorServiceTest {

    @Mock
    private MdmFormRuleFieldValidatorMapper mapper;
    @Mock
    private MdmFormRuleFieldMapper mdmFormRuleFieldMapper;
    @Mock
    private FormRuleCache formRuleCache;

    private MdmFormRuleFieldValidatorService validatorService;

    @BeforeEach
    void setUp() {
        validatorService = new MdmFormRuleFieldValidatorService();
        ReflectionTestUtils.setField(validatorService, "mapper", mapper);
        ReflectionTestUtils.setField(validatorService, "mdmFormRuleFieldMapper", mdmFormRuleFieldMapper);
        ReflectionTestUtils.setField(validatorService, "formRuleCache", formRuleCache);
    }

    private MdmFormRuleFieldValidatorDto dto(String formRuleCode, String fieldCode, String validatorType) {
        MdmFormRuleFieldValidatorDto dto = new MdmFormRuleFieldValidatorDto();
        dto.setFormRuleCode(formRuleCode);
        dto.setFieldCode(fieldCode);
        dto.setValidatorType(validatorType);
        return dto;
    }

    @Test
    void getFormRuleFieldValidatorListShouldDelegate() {
        List<MdmFormRuleFieldValidatorDto> list = List.of(dto("R1", "$.name", "REQUIRED"));
        when(mapper.getFormRuleFieldValidatorList("R1")).thenReturn(list);

        assertEquals(list, validatorService.getFormRuleFieldValidatorList("R1"));
    }

    @Test
    void getFormRuleFieldValidatorList4CheckShouldPassMethodAndUri() {
        List<MdmFormRuleFieldValidatorDto> list = List.of(dto("R1", "$.name", "REQUIRED"));
        when(mapper.getFormRuleFieldValidatorList4Check(any(MdmFormRule.class))).thenReturn(list);

        List<MdmFormRuleFieldValidatorDto> result = validatorService.getFormRuleFieldValidatorList4Check("POST", "/save");

        assertEquals(list, result);
        ArgumentCaptor<MdmFormRule> captor = ArgumentCaptor.forClass(MdmFormRule.class);
        verify(mapper).getFormRuleFieldValidatorList4Check(captor.capture());
        assertEquals("POST", captor.getValue().getApiMethod());
        assertEquals("/save", captor.getValue().getApiUri());
    }

    @Test
    void saveBatchShouldReturnZeroAndSkipCacheForEmptyInput() {
        assertEquals(0, validatorService.saveBatch(List.of()));
        verify(formRuleCache, never()).clearCache();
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
        MdmFormRuleFieldValidatorDto f1Required = dto("R1", "F1", "REQUIRED");
        f1Required.setSort(1);
        f1Required.setValidatorPattern("p-new");
        f1Required.setValidatorFunction("f-new");
        f1Required.setTemplateCode("t-new");
        f1Required.setMsgTemplate("m-new");
        MdmFormRuleFieldValidatorDto f1Template = dto("R1", "F1", "TEMPLATE");
        MdmFormRuleFieldValidatorDto f2Required = dto("R1", "F2", "REQUIRED");
        f2Required.setFieldName("F2 字段");

        // 已保存字段：F1（sort/名称不同 → 修改）、F9（不再使用 → 删除）
        MdmFormRuleField savedFieldF1 = new MdmFormRuleField();
        savedFieldF1.setId(1L);
        savedFieldF1.setFieldCode("F1");
        savedFieldF1.setSort(99);
        savedFieldF1.setFieldName("F1 旧");
        MdmFormRuleField savedFieldF9 = new MdmFormRuleField();
        savedFieldF9.setId(9L);
        savedFieldF9.setFieldCode("F9");
        when(mdmFormRuleFieldMapper.selectByEntity(any(MdmFormRuleField.class)))
                .thenReturn(List.of(savedFieldF1, savedFieldF9));
        when(mdmFormRuleFieldMapper.insertBatch(anyList())).thenReturn(1);
        when(mdmFormRuleFieldMapper.deleteByIds(anyList())).thenReturn(1);
        when(mdmFormRuleFieldMapper.updateByIdSelective(any(MdmFormRuleField.class))).thenReturn(1);

        // 已保存验证器：F1:REQUIRED（属性不同 → 修改）、F1:EXPIRED（不再使用 → 删除）
        MdmFormRuleFieldValidator savedValidator = new MdmFormRuleFieldValidator();
        savedValidator.setId(10L);
        savedValidator.setFieldCode("F1");
        savedValidator.setValidatorType("REQUIRED");
        savedValidator.setSort(99);
        savedValidator.setValidatorPattern("p-old");
        savedValidator.setValidatorFunction("f-old");
        savedValidator.setTemplateCode("t-old");
        savedValidator.setMsgTemplate("m-old");
        MdmFormRuleFieldValidator expiredValidator = new MdmFormRuleFieldValidator();
        expiredValidator.setId(11L);
        expiredValidator.setFieldCode("F1");
        expiredValidator.setValidatorType("EXPIRED");
        when(mapper.selectByEntity(any(MdmFormRuleFieldValidator.class))).thenReturn(List.of(savedValidator, expiredValidator));
        when(mapper.deleteByIds(anyList())).thenReturn(1);
        when(mapper.updateByIdSelective(any(MdmFormRuleFieldValidator.class))).thenReturn(1);

        Integer rt = validatorService.saveBatch(List.of(f1Required, f1Template, f2Required));

        assertTrue(rt > 0);
        verify(formRuleCache).clearCache();
        verify(mdmFormRuleFieldMapper).insertBatch(anyList());
        verify(mdmFormRuleFieldMapper).deleteByIds(List.of(9L));
        verify(mdmFormRuleFieldMapper).updateByIdSelective(savedFieldF1);
        assertEquals("p-new", savedValidator.getValidatorPattern());
        verify(mapper).insertBatch(anyList());
        verify(mapper).deleteByIds(List.of(11L));
        verify(mapper).updateByIdSelective(savedValidator);
    }

    @Test
    void saveBatchShouldSkipCacheWhenNothingChanged() {
        MdmFormRuleFieldValidatorDto unchanged = dto("R1", "F1", "REQUIRED");
        unchanged.setSort(1);
        unchanged.setValidatorPattern("p");
        unchanged.setValidatorFunction("f");
        unchanged.setTemplateCode("t");
        unchanged.setMsgTemplate("m");

        MdmFormRuleField savedField = new MdmFormRuleField();
        savedField.setId(1L);
        savedField.setFieldCode("F1");
        savedField.setSort(1);
        savedField.setFieldName(unchanged.getFieldName());
        when(mdmFormRuleFieldMapper.selectByEntity(any(MdmFormRuleField.class))).thenReturn(List.of(savedField));

        MdmFormRuleFieldValidator savedValidator = new MdmFormRuleFieldValidator();
        savedValidator.setId(10L);
        savedValidator.setFieldCode("F1");
        savedValidator.setValidatorType("REQUIRED");
        savedValidator.setSort(1);
        savedValidator.setValidatorPattern("p");
        savedValidator.setValidatorFunction("f");
        savedValidator.setTemplateCode("t");
        savedValidator.setMsgTemplate("m");
        when(mapper.selectByEntity(any(MdmFormRuleFieldValidator.class))).thenReturn(List.of(savedValidator));

        assertEquals(0, validatorService.saveBatch(List.of(unchanged)));
        verify(formRuleCache, never()).clearCache();
        verify(mdmFormRuleFieldMapper, never()).insertBatch(anyList());
    }

}
