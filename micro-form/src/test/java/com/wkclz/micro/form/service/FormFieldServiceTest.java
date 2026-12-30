package com.wkclz.micro.form.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.micro.form.bean.enums.VersionStatusEnum;
import com.wkclz.micro.form.mapper.FormFieldMapper;
import com.wkclz.micro.form.mapper.FormVersionMapper;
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
 * 字段集服务单元测试：按版本查询、整版保存（仅 DRAFT 可写/编码唯一/全量替换含 sort）
 */
@ExtendWith(MockitoExtension.class)
class FormFieldServiceTest {

    @Mock
    private FormFieldMapper mapper;
    @Mock
    private FormVersionMapper formVersionMapper;

    private FormFieldService fieldService;

    @BeforeEach
    void setUp() {
        fieldService = new FormFieldService();
        ReflectionTestUtils.setField(fieldService, "mapper", mapper);
        ReflectionTestUtils.setField(fieldService, "formVersionMapper", formVersionMapper);
    }

    private FormField field(String fieldCode) {
        FormField field = new FormField();
        field.setFieldCode(fieldCode);
        field.setFieldType("INPUT");
        field.setLabel(fieldCode);
        field.setSort(1);
        return field;
    }

    private FormVersion version(String status) {
        FormVersion version = new FormVersion();
        version.setId(1L);
        version.setFormCode("F1");
        version.setFormVersion(1);
        version.setVersionStatus(status);
        return version;
    }

    @Test
    void getFieldsShouldDelegateWithOrderBy() {
        when(mapper.selectByEntity(any(FormField.class))).thenReturn(List.of(field("userName")));

        List<FormField> fields = fieldService.getFields("F1", 1);

        assertEquals(1, fields.size());
    }

    @Test
    void saveFieldsShouldRejectInvalidParams() {
        ValidationException blankCode = assertThrows(ValidationException.class,
            () -> fieldService.saveFields(" ", 1, List.of(field("a"))));
        assertEquals("表单编码不能为空", blankCode.getMessage());

        ValidationException nullVersion = assertThrows(ValidationException.class,
            () -> fieldService.saveFields("F1", null, List.of(field("a"))));
        assertEquals("版本号不能为空", nullVersion.getMessage());

        ValidationException nullFields = assertThrows(ValidationException.class,
            () -> fieldService.saveFields("F1", 1, null));
        assertEquals("字段集不能为空", nullFields.getMessage());
    }

    @Test
    void saveFieldsShouldThrowWhenVersionAbsent() {
        when(formVersionMapper.selectOneByEntity(any(FormVersion.class))).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> fieldService.saveFields("F1", 9, List.of()));
        assertEquals("版本不存在: F1 v9", ex.getMessage());
    }

    @Test
    void saveFieldsShouldRejectNonDraftVersion() {
        when(formVersionMapper.selectOneByEntity(any(FormVersion.class))).thenReturn(version(VersionStatusEnum.PUBLISHED.name()));

        ValidationException ex = assertThrows(ValidationException.class,
            () -> fieldService.saveFields("F1", 1, List.of(field("a"))));
        assertEquals("已发布版本内容不可修改，请开新草稿编辑", ex.getMessage());
        verify(mapper, never()).insertBatch(anyList());
    }

    @Test
    void saveFieldsShouldRejectBlankFieldCode() {
        when(formVersionMapper.selectOneByEntity(any(FormVersion.class))).thenReturn(version(VersionStatusEnum.DRAFT.name()));

        FormField blank = field(" ");
        ValidationException ex = assertThrows(ValidationException.class,
            () -> fieldService.saveFields("F1", 1, List.of(blank)));
        assertEquals("字段编码不能为空", ex.getMessage());
    }

    @Test
    void saveFieldsShouldRejectDuplicatedFieldCode() {
        when(formVersionMapper.selectOneByEntity(any(FormVersion.class))).thenReturn(version(VersionStatusEnum.DRAFT.name()));

        ValidationException ex = assertThrows(ValidationException.class,
            () -> fieldService.saveFields("F1", 1, List.of(field("a"), field("a"))));
        assertEquals("字段编码重复: a", ex.getMessage());
    }

    @Test
    void saveFieldsShouldFullReplaceWithSort() {
        when(formVersionMapper.selectOneByEntity(any(FormVersion.class))).thenReturn(version(VersionStatusEnum.DRAFT.name()));
        FormField old = field("old");
        old.setId(11L);
        when(mapper.selectByEntity(any(FormField.class))).thenReturn(List.of(old));
        when(mapper.insertBatch(anyList())).thenReturn(1);

        List<FormField> newFields = List.of(field("a"), field("b"));
        List<FormField> saved = fieldService.saveFields("F1", 1, newFields);

        assertEquals(2, saved.size());
        assertEquals("F1", saved.get(0).getFormCode());
        assertEquals(1, saved.get(0).getFormVersion());
        verify(mapper).deleteByIds(List.of(11L));
        verify(mapper).insertBatch(newFields);
    }

    @Test
    void saveFieldsShouldAllowEmptyFieldsToClearAll() {
        when(formVersionMapper.selectOneByEntity(any(FormVersion.class))).thenReturn(version(VersionStatusEnum.DRAFT.name()));
        FormField old = field("old");
        old.setId(11L);
        when(mapper.selectByEntity(any(FormField.class))).thenReturn(List.of(old));

        List<FormField> saved = fieldService.saveFields("F1", 1, List.of());

        assertEquals(0, saved.size());
        verify(mapper).deleteByIds(List.of(11L));
        verify(mapper, never()).insertBatch(anyList());
    }

    @Test
    void saveFieldsShouldSkipDeleteWhenNoOldFields() {
        when(formVersionMapper.selectOneByEntity(any(FormVersion.class))).thenReturn(version(VersionStatusEnum.DRAFT.name()));
        when(mapper.selectByEntity(any(FormField.class))).thenReturn(List.of());

        fieldService.saveFields("F1", 1, List.of(field("a")));

        verify(mapper, never()).deleteByIds(anyList());
        verify(mapper).insertBatch(anyList());
    }

}
