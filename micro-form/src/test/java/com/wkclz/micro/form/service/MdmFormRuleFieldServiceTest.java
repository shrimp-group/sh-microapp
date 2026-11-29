package com.wkclz.micro.form.service;

import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.entity.MdmFormRuleField;
import com.wkclz.micro.form.mapper.MdmFormRuleFieldMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 表单校验项服务单元测试：创建/修改/save 路由/删除
 */
@ExtendWith(MockitoExtension.class)
class MdmFormRuleFieldServiceTest {

    @Mock
    private MdmFormRuleFieldMapper mapper;

    private MdmFormRuleFieldService fieldService;

    @BeforeEach
    void setUp() {
        fieldService = new MdmFormRuleFieldService();
        ReflectionTestUtils.setField(fieldService, "mapper", mapper);
    }

    @Test
    void createShouldInsert() {
        MdmFormRuleField entity = new MdmFormRuleField();
        entity.setFieldCode("$.name");

        MdmFormRuleField result = fieldService.create(entity);

        assertNotNull(result);
        verify(mapper).insert(entity);
    }

    @Test
    void updateShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        MdmFormRuleField entity = new MdmFormRuleField();
        entity.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> fieldService.update(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldCopyNonNullAndSelectiveUpdate() {
        MdmFormRuleField oldEntity = new MdmFormRuleField();
        oldEntity.setId(1L);
        oldEntity.setFieldCode("$.name");
        oldEntity.setFieldName("旧名称");
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        MdmFormRuleField entity = new MdmFormRuleField();
        entity.setId(1L);
        entity.setFieldName("新名称");
        MdmFormRuleField result = fieldService.update(entity);

        assertEquals("新名称", result.getFieldName());
        verify(mapper).updateByIdSelective(oldEntity);
    }

    @Test
    void saveShouldRouteToCreateWhenIdAbsent() {
        MdmFormRuleField entity = new MdmFormRuleField();

        MdmFormRuleField result = fieldService.save(entity);

        assertNotNull(result);
        verify(mapper).insert(entity);
    }

    @Test
    void saveShouldRouteToUpdateWhenIdPresent() {
        MdmFormRuleField oldEntity = new MdmFormRuleField();
        oldEntity.setId(1L);
        oldEntity.setFieldCode("$.name");
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        MdmFormRuleField entity = new MdmFormRuleField();
        entity.setId(1L);

        assertSame(oldEntity, fieldService.save(entity));
        verify(mapper).updateByIdSelective(oldEntity);
    }

    @Test
    void removeShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        MdmFormRuleField entity = new MdmFormRuleField();
        entity.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> fieldService.remove(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void removeShouldDeleteById() {
        MdmFormRuleField oldEntity = new MdmFormRuleField();
        oldEntity.setId(1L);
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        MdmFormRuleField entity = new MdmFormRuleField();
        entity.setId(1L);
        assertSame(oldEntity, fieldService.remove(entity));
        verify(mapper).deleteByIdEntity(oldEntity);
    }

}
