package com.wkclz.micro.validate.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.validate.bean.entity.ValidateRuleValidatorTemplate;
import com.wkclz.micro.validate.cache.ValidateRuleCache;
import com.wkclz.micro.validate.mapper.ValidateRuleValidatorTemplateMapper;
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
class ValidateRuleValidatorTemplateServiceTest {

    @Mock
    private ValidateRuleValidatorTemplateMapper mapper;
    @Mock
    private ValidateRuleCache validateRuleCache;

    private ValidateRuleValidatorTemplateService templateService;

    @BeforeEach
    void setUp() {
        templateService = new ValidateRuleValidatorTemplateService();
        ReflectionTestUtils.setField(templateService, "mapper", mapper);
        ReflectionTestUtils.setField(templateService, "validateRuleCache", validateRuleCache);
    }

    @Test
    void getValidatorTemplatePageShouldReturnPageData() {
        Page<ValidateRuleValidatorTemplate> page = new Page<>(1, 10);
        page.add(new ValidateRuleValidatorTemplate());
        page.setTotal(1);
        when(mapper.getValidatorTemplateList(any(ValidateRuleValidatorTemplate.class))).thenReturn(page);

        PageData<ValidateRuleValidatorTemplate> result =
                templateService.getValidatorTemplatePage(new ValidateRuleValidatorTemplate());

        assertEquals(1, result.getRecords().size());
    }

    @Test
    void createShouldInsertAndClearCache() {
        ValidateRuleValidatorTemplate entity = new ValidateRuleValidatorTemplate();
        entity.setTemplateCode("T1");

        ValidateRuleValidatorTemplate result = templateService.create(entity);

        assertNotNull(result);
        verify(mapper).insert(entity);
        verify(validateRuleCache).clearCache();
    }

    @Test
    void updateShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidateRuleValidatorTemplate entity = new ValidateRuleValidatorTemplate();
        entity.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> templateService.update(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldCopyNonNullAndClearCache() {
        ValidateRuleValidatorTemplate oldEntity = new ValidateRuleValidatorTemplate();
        oldEntity.setId(1L);
        oldEntity.setTemplateCode("T1");
        oldEntity.setTemplateName("旧模板");
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        ValidateRuleValidatorTemplate entity = new ValidateRuleValidatorTemplate();
        entity.setId(1L);
        entity.setTemplateName("新模板");
        ValidateRuleValidatorTemplate result = templateService.update(entity);

        assertEquals("新模板", result.getTemplateName());
        verify(mapper).updateByIdSelective(oldEntity);
        verify(validateRuleCache).clearCache();
    }

    @Test
    void removeShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidateRuleValidatorTemplate entity = new ValidateRuleValidatorTemplate();
        entity.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> templateService.remove(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void removeShouldDeleteAndClearCache() {
        ValidateRuleValidatorTemplate oldEntity = new ValidateRuleValidatorTemplate();
        oldEntity.setId(1L);
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        ValidateRuleValidatorTemplate entity = new ValidateRuleValidatorTemplate();
        entity.setId(1L);
        ValidateRuleValidatorTemplate result = templateService.remove(entity);

        assertEquals(1L, result.getId());
        verify(mapper).deleteByIdEntity(oldEntity);
        verify(validateRuleCache).clearCache();
    }

}
