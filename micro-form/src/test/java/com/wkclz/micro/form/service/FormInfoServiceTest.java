package com.wkclz.micro.form.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.entity.FormInfo;
import com.wkclz.micro.form.bean.entity.FormData;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.micro.form.bean.enums.FormStatusEnum;
import com.wkclz.micro.form.bean.enums.VersionStatusEnum;
import com.wkclz.micro.form.mapper.FormDataMapper;
import com.wkclz.micro.form.mapper.FormFieldMapper;
import com.wkclz.micro.form.mapper.FormInfoMapper;
import com.wkclz.micro.form.mapper.FormVersionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 表单主表服务单元测试：分页/详情/创建（自动 v1 草稿/唯一性）/修改（启停校验/乐观锁）/删除（数据实例守卫/级联）
 * <p>
 * mapper 字段声明在 BaseService 父类（泛型字段），@InjectMocks 无法注入，改为手动反射注入
 */
@ExtendWith(MockitoExtension.class)
class FormInfoServiceTest {

    @Mock
    private FormInfoMapper mapper;
    @Mock
    private FormDataMapper formDataMapper;
    @Mock
    private FormFieldMapper formFieldMapper;
    @Mock
    private FormVersionMapper formVersionMapper;

    private FormInfoService formInfoService;

    @BeforeEach
    void setUp() {
        formInfoService = new FormInfoService();
        ReflectionTestUtils.setField(formInfoService, "mapper", mapper);
        ReflectionTestUtils.setField(formInfoService, "formDataMapper", formDataMapper);
        ReflectionTestUtils.setField(formInfoService, "formFieldMapper", formFieldMapper);
        ReflectionTestUtils.setField(formInfoService, "formVersionMapper", formVersionMapper);
    }

    private FormInfo form(String formCode) {
        FormInfo form = new FormInfo();
        form.setId(1L);
        form.setFormCode(formCode);
        form.setFormName("表单");
        form.setFormStatus(FormStatusEnum.ENABLED.name());
        form.setCurrentVersion(0);
        form.setVersion(1);
        return form;
    }

    @Test
    void getFormPageShouldReturnPageData() {
        Page<FormInfo> page = new Page<>(1, 10);
        page.add(form("F1"));
        page.setTotal(1);
        when(mapper.getFormList(any(FormInfo.class))).thenReturn(page);

        PageData<FormInfo> result = formInfoService.getFormPage(new FormInfo());

        assertEquals(1, result.getRecords().size());
        assertEquals(1L, result.getTotal());
    }

    @Test
    void getEnabledFormPageShouldReturnPageData() {
        Page<FormInfo> page = new Page<>(1, 10);
        page.setTotal(0);
        when(mapper.getEnabledFormList(any(FormInfo.class))).thenReturn(page);

        PageData<FormInfo> result = formInfoService.getEnabledFormPage(new FormInfo());

        assertEquals(0, result.getRecords().size());
    }

    @Test
    void getFormInfoShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> formInfoService.getFormInfo(1L));
        assertEquals("表单不存在: 1", ex.getMessage());
    }

    @Test
    void getFormInfoShouldReturnForm() {
        when(mapper.selectById(1L)).thenReturn(form("F1"));

        assertNotNull(formInfoService.getFormInfo(1L));
    }

    @Test
    void createShouldRejectBlankCodeAndName() {
        FormInfo blankCode = new FormInfo();
        blankCode.setFormName("表单");
        ValidationException codeEx = assertThrows(ValidationException.class, () -> formInfoService.create(blankCode));
        assertEquals("表单编码不能为空", codeEx.getMessage());

        FormInfo blankName = new FormInfo();
        blankName.setFormCode("F1");
        ValidationException nameEx = assertThrows(ValidationException.class, () -> formInfoService.create(blankName));
        assertEquals("表单名称不能为空", nameEx.getMessage());
    }

    @Test
    void createShouldThrowWhenFormCodeTaken() {
        when(mapper.selectOneByEntity(any(FormInfo.class))).thenReturn(form("F1"));

        FormInfo param = new FormInfo();
        param.setFormCode("F1");
        param.setFormName("表单");
        ValidationException ex = assertThrows(ValidationException.class, () -> formInfoService.create(param));
        assertEquals("表单编码已存在: F1", ex.getMessage());
    }

    @Test
    void createShouldInsertFormAndV1Draft() {
        when(mapper.selectOneByEntity(any(FormInfo.class))).thenReturn(null);

        FormInfo param = new FormInfo();
        param.setFormCode("F1");
        param.setFormName("表单");
        FormInfo created = formInfoService.create(param);

        assertEquals(FormStatusEnum.ENABLED.name(), created.getFormStatus());
        assertEquals(0, created.getCurrentVersion());
        verify(mapper).insert(param);
        verify(formVersionMapper).insert(argThat(version -> version.getFormCode().equals("F1")
            && version.getFormVersion() == 1
            && VersionStatusEnum.DRAFT.name().equals(version.getVersionStatus())));
    }

    @Test
    void updateShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        FormInfo param = new FormInfo();
        param.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> formInfoService.update(param));
        assertEquals("表单不存在: 1", ex.getMessage());
    }

    @Test
    void updateShouldThrowWhenStatusInvalid() {
        when(mapper.selectById(1L)).thenReturn(form("F1"));

        FormInfo param = new FormInfo();
        param.setId(1L);
        param.setFormStatus("DELETED");
        ValidationException ex = assertThrows(ValidationException.class, () -> formInfoService.update(param));
        assertEquals("非法的表单状态: DELETED", ex.getMessage());
    }

    @Test
    void updateShouldApplyNameAndStatus() {
        when(mapper.selectById(1L)).thenReturn(form("F1"));
        when(mapper.updateById(any(FormInfo.class))).thenReturn(1);

        FormInfo param = new FormInfo();
        param.setId(1L);
        param.setFormName("新名称");
        param.setFormStatus(FormStatusEnum.DISABLED.name());
        FormInfo updated = formInfoService.update(param);

        assertEquals("新名称", updated.getFormName());
        assertEquals(FormStatusEnum.DISABLED.name(), updated.getFormStatus());
        verify(mapper).updateById(updated);
    }

    @Test
    void updateShouldKeepFieldsWhenParamsNull() {
        FormInfo old = form("F1");
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateById(any(FormInfo.class))).thenReturn(1);

        FormInfo param = new FormInfo();
        param.setId(1L);
        formInfoService.update(param);

        // 未提交改名/启停：保留库中原值
        assertEquals("表单", old.getFormName());
        assertEquals(FormStatusEnum.ENABLED.name(), old.getFormStatus());
    }

    @Test
    void updateShouldThrowWhenOptimisticLockMissed() {
        when(mapper.selectById(1L)).thenReturn(form("F1"));
        when(mapper.updateById(any(FormInfo.class))).thenReturn(0);

        FormInfo param = new FormInfo();
        param.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> formInfoService.update(param));
        assertEquals("表单正在被其他操作处理，请刷新后重试", ex.getMessage());
    }

    @Test
    void removeShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> formInfoService.remove(1L));
        assertEquals("表单不存在: 1", ex.getMessage());
    }

    @Test
    void removeShouldThrowWhenDataExists() {
        when(mapper.selectById(1L)).thenReturn(form("F1"));
        when(formDataMapper.selectCountByEntity(any(FormData.class))).thenReturn(2L);

        ValidationException ex = assertThrows(ValidationException.class, () -> formInfoService.remove(1L));
        assertEquals("表单已产生数据实例，请先清理数据后再删除", ex.getMessage());
        verify(formFieldMapper, never()).deleteByIds(anyList());
    }

    @Test
    void removeShouldCascadeChildrenThenForm() {
        when(mapper.selectById(1L)).thenReturn(form("F1"));
        when(formDataMapper.selectCountByEntity(any(FormData.class))).thenReturn(0L);

        FormField field = new FormField();
        field.setId(11L);
        when(formFieldMapper.selectByEntity(any(FormField.class))).thenReturn(List.of(field));
        FormVersion version = new FormVersion();
        version.setId(21L);
        when(formVersionMapper.selectByEntity(any(FormVersion.class))).thenReturn(List.of(version));
        when(mapper.deleteById(1L)).thenReturn(1);

        Integer removed = formInfoService.remove(1L);

        assertEquals(1, removed);
        verify(formFieldMapper).deleteByIds(List.of(11L));
        verify(formVersionMapper).deleteByIds(List.of(21L));
        verify(mapper).deleteById(1L);
    }

    @Test
    void removeShouldSkipEmptyChildren() {
        when(mapper.selectById(1L)).thenReturn(form("F1"));
        when(formDataMapper.selectCountByEntity(any(FormData.class))).thenReturn(0L);
        when(formFieldMapper.selectByEntity(any(FormField.class))).thenReturn(List.of());
        when(formVersionMapper.selectByEntity(any(FormVersion.class))).thenReturn(List.of());
        when(mapper.deleteById(1L)).thenReturn(1);

        formInfoService.remove(1L);

        verify(formFieldMapper, never()).deleteByIds(anyList());
        verify(formVersionMapper, never()).deleteByIds(anyList());
    }

    @Test
    void getEnabledFormShouldThrowWhenAbsentOrDisabled() {
        when(mapper.selectOneByEntity(any(FormInfo.class))).thenReturn(null);
        ValidationException absent = assertThrows(ValidationException.class, () -> formInfoService.getEnabledForm("F404"));
        assertEquals("表单不存在或已停用: F404", absent.getMessage());

        FormInfo disabled = form("F1");
        disabled.setFormStatus(FormStatusEnum.DISABLED.name());
        when(mapper.selectOneByEntity(any(FormInfo.class))).thenReturn(disabled);
        assertThrows(ValidationException.class, () -> formInfoService.getEnabledForm("F1"));
    }

    @Test
    void getEnabledFormShouldReturnEnabledForm() {
        when(mapper.selectOneByEntity(any(FormInfo.class))).thenReturn(form("F1"));

        FormInfo result = formInfoService.getEnabledForm("F1");

        assertEquals("F1", result.getFormCode());
    }

}
