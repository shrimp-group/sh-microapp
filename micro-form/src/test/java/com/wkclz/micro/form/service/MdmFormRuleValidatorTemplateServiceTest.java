package com.wkclz.micro.form.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.entity.MdmFormRuleValidatorTemplate;
import com.wkclz.micro.form.cache.FormRuleCache;
import com.wkclz.micro.form.mapper.MdmFormRuleValidatorTemplateMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 表单校验规则模板服务单元测试：分页、创建/修改/删除后缓存刷新、唯一性占位、不存在异常
 */
@ExtendWith(MockitoExtension.class)
class MdmFormRuleValidatorTemplateServiceTest {

    @Mock
    private MdmFormRuleValidatorTemplateMapper mapper;
    @Mock
    private FormRuleCache formRuleCache;

    private MdmFormRuleValidatorTemplateService templateService;

    @BeforeEach
    void setUp() {
        templateService = new MdmFormRuleValidatorTemplateService();
        ReflectionTestUtils.setField(templateService, "mapper", mapper);
        ReflectionTestUtils.setField(templateService, "formRuleCache", formRuleCache);
    }

    @Test
    void getValidatorTemplatePageShouldReturnPageData() {
        Page<MdmFormRuleValidatorTemplate> page = new Page<>(1, 10);
        page.add(new MdmFormRuleValidatorTemplate());
        page.setTotal(1);
        when(mapper.getValidatorTemplateList(any(MdmFormRuleValidatorTemplate.class))).thenReturn(page);

        PageData<MdmFormRuleValidatorTemplate> result =
                templateService.getValidatorTemplatePage(new MdmFormRuleValidatorTemplate());

        assertEquals(1, result.getRecords().size());
    }

    @Test
    void createShouldInsertAndClearCache() {
        MdmFormRuleValidatorTemplate entity = new MdmFormRuleValidatorTemplate();
        entity.setTemplateCode("T1");

        MdmFormRuleValidatorTemplate result = templateService.create(entity);

        assertNotNull(result);
        verify(mapper).insert(entity);
        verify(formRuleCache).clearCache();
    }

    @Test
    void updateShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        MdmFormRuleValidatorTemplate entity = new MdmFormRuleValidatorTemplate();
        entity.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> templateService.update(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldCopyNonNullAndClearCache() {
        MdmFormRuleValidatorTemplate oldEntity = new MdmFormRuleValidatorTemplate();
        oldEntity.setId(1L);
        oldEntity.setTemplateCode("T1");
        oldEntity.setTemplateName("旧模板");
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        MdmFormRuleValidatorTemplate entity = new MdmFormRuleValidatorTemplate();
        entity.setId(1L);
        entity.setTemplateName("新模板");
        MdmFormRuleValidatorTemplate result = templateService.update(entity);

        assertEquals("新模板", result.getTemplateName());
        verify(mapper).updateByIdSelective(oldEntity);
        verify(formRuleCache).clearCache();
    }

    @Test
    void removeShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        MdmFormRuleValidatorTemplate entity = new MdmFormRuleValidatorTemplate();
        entity.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> templateService.remove(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void removeShouldDeleteAndClearCache() {
        MdmFormRuleValidatorTemplate oldEntity = new MdmFormRuleValidatorTemplate();
        oldEntity.setId(1L);
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        MdmFormRuleValidatorTemplate entity = new MdmFormRuleValidatorTemplate();
        entity.setId(1L);
        MdmFormRuleValidatorTemplate result = templateService.remove(entity);

        assertEquals(1L, result.getId());
        verify(mapper).deleteByIdEntity(oldEntity);
        verify(formRuleCache).clearCache();
    }

}
