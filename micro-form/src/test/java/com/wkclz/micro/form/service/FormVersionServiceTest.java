package com.wkclz.micro.form.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.entity.FormInfo;
import com.wkclz.micro.form.bean.entity.FormData;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.micro.form.bean.enums.VersionStatusEnum;
import com.wkclz.micro.form.cache.FormCache;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 版本状态机服务单元测试：分页/详情/开新草稿（max+1/草稿互斥）/发布（字段校验/CAS/归档/主表版本/广播）/删除（数据守卫/CAS）
 * <p>
 * mapper 字段声明在 BaseService 父类（泛型字段），@InjectMocks 无法注入，改为手动反射注入
 */
@ExtendWith(MockitoExtension.class)
class FormVersionServiceTest {

    @Mock
    private FormVersionMapper mapper;
    @Mock
    private FormCache formCache;
    @Mock
    private FormInfoMapper formInfoMapper;
    @Mock
    private FormDataMapper formDataMapper;
    @Mock
    private FormFieldMapper formFieldMapper;

    private FormVersionService versionService;

    @BeforeEach
    void setUp() {
        versionService = new FormVersionService();
        ReflectionTestUtils.setField(versionService, "mapper", mapper);
        ReflectionTestUtils.setField(versionService, "formCache", formCache);
        ReflectionTestUtils.setField(versionService, "formInfoMapper", formInfoMapper);
        ReflectionTestUtils.setField(versionService, "formDataMapper", formDataMapper);
        ReflectionTestUtils.setField(versionService, "formFieldMapper", formFieldMapper);
    }

    private FormVersion version(Long id, int formVersion, String status) {
        FormVersion version = new FormVersion();
        version.setId(id);
        version.setFormCode("F1");
        version.setFormVersion(formVersion);
        version.setVersionStatus(status);
        return version;
    }

    private FormField field(String fieldCode) {
        FormField field = new FormField();
        field.setFieldCode(fieldCode);
        return field;
    }

    private FormInfo form() {
        FormInfo form = new FormInfo();
        form.setId(9L);
        form.setFormCode("F1");
        form.setFormStatus("ENABLED");
        form.setVersion(1);
        return form;
    }

    private void mockFormExists() {
        when(formInfoMapper.selectOneByEntity(any(FormInfo.class))).thenReturn(form());
    }

    @Test
    void getVersionPageShouldReturnPageData() {
        Page<FormVersion> page = new Page<>(1, 10);
        page.add(version(1L, 1, VersionStatusEnum.DRAFT.name()));
        page.setTotal(1);
        when(mapper.getFormVersionList(any(FormVersion.class))).thenReturn(page);

        PageData<FormVersion> result = versionService.getVersionPage(new FormVersion());

        assertEquals(1, result.getRecords().size());
    }

    @Test
    void getVersionInfoShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.getVersionInfo(1L));
        assertEquals("版本不存在: 1", ex.getMessage());
    }

    @Test
    void getVersionInfoShouldReturnVersionWithFields() {
        when(mapper.selectById(1L)).thenReturn(version(1L, 2, VersionStatusEnum.PUBLISHED.name()));
        when(formFieldMapper.selectByEntity(any(FormField.class))).thenReturn(List.of(field("userName")));

        FormVersionService.VersionInfo info = versionService.getVersionInfo(1L);

        assertEquals(2, info.version().getFormVersion());
        assertEquals(1, info.fields().size());
    }

    @Test
    void createDraftShouldRejectBlankFormCode() {
        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.createDraft(" "));
        assertEquals("表单编码不能为空", ex.getMessage());
    }

    @Test
    void createDraftShouldThrowWhenFormAbsent() {
        when(formInfoMapper.selectOneByEntity(any(FormInfo.class))).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.createDraft("F404"));
        assertEquals("表单不存在: F404", ex.getMessage());
    }

    @Test
    void createDraftShouldThrowWhenDraftExists() {
        mockFormExists();
        when(mapper.selectByEntity(any(FormVersion.class))).thenReturn(List.of(version(1L, 1, VersionStatusEnum.DRAFT.name())));

        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.createDraft("F1"));
        assertEquals("已有草稿版本，请先编辑或发布现有草稿", ex.getMessage());
    }

    @Test
    void createDraftShouldCreateMaxPlusOne() {
        mockFormExists();
        // 既有 v1 PUBLISHED 与 v2 ARCHIVED：新草稿应为 v3
        when(mapper.selectByEntity(any(FormVersion.class))).thenReturn(List.of(
                version(1L, 1, VersionStatusEnum.PUBLISHED.name()),
                version(2L, 2, VersionStatusEnum.ARCHIVED.name())));

        FormVersion draft = versionService.createDraft("F1");

        assertEquals(3, draft.getFormVersion());
        assertEquals(VersionStatusEnum.DRAFT.name(), draft.getVersionStatus());
        verify(mapper).insert(draft);
    }

    @Test
    void createDraftShouldCreateV1WhenNoVersion() {
        mockFormExists();
        when(mapper.selectByEntity(any(FormVersion.class))).thenReturn(List.of());

        FormVersion draft = versionService.createDraft("F1");

        assertEquals(1, draft.getFormVersion());
        verify(mapper).insert(draft);
    }

    @Test
    void publishShouldThrowWhenVersionAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.publish(1L));
        assertEquals("版本不存在: 1", ex.getMessage());
    }

    @Test
    void publishShouldThrowWhenFieldsEmpty() {
        when(mapper.selectById(1L)).thenReturn(version(1L, 1, VersionStatusEnum.DRAFT.name()));
        when(formFieldMapper.selectByEntity(any(FormField.class))).thenReturn(List.of());

        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.publish(1L));
        assertEquals("字段集为空，无法发布", ex.getMessage());
    }

    @Test
    void publishShouldThrowWhenFieldCodeDuplicated() {
        when(mapper.selectById(1L)).thenReturn(version(1L, 1, VersionStatusEnum.DRAFT.name()));
        when(formFieldMapper.selectByEntity(any(FormField.class))).thenReturn(List.of(field("userName"), field("userName")));

        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.publish(1L));
        assertEquals("字段编码重复: userName", ex.getMessage());
    }

    @Test
    void publishShouldThrowWhenCasMissed() {
        when(mapper.selectById(1L)).thenReturn(version(1L, 1, VersionStatusEnum.DRAFT.name()));
        when(formFieldMapper.selectByEntity(any(FormField.class))).thenReturn(List.of(field("userName")));
        when(mapper.publishDraft(any(FormVersion.class))).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.publish(1L));
        assertEquals("仅 DRAFT 版本可发布", ex.getMessage());
        verify(formCache, never()).clearCache();
    }

    @Test
    void publishShouldThrowWhenFormAbsent() {
        when(mapper.selectById(1L)).thenReturn(version(1L, 1, VersionStatusEnum.DRAFT.name()));
        when(formFieldMapper.selectByEntity(any(FormField.class))).thenReturn(List.of(field("userName")));
        when(mapper.publishDraft(any(FormVersion.class))).thenReturn(1);
        when(formInfoMapper.selectOneByEntity(any(FormInfo.class))).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.publish(1L));
        assertEquals("表单不存在: F1", ex.getMessage());
    }

    @Test
    void publishShouldArchiveOldAndRefreshCache() {
        when(mapper.selectById(1L)).thenReturn(version(1L, 2, VersionStatusEnum.DRAFT.name()));
        when(formFieldMapper.selectByEntity(any(FormField.class))).thenReturn(List.of(field("userName"), field("age")));
        when(mapper.publishDraft(any(FormVersion.class))).thenReturn(1);
        mockFormExists();
        when(formInfoMapper.updateById(any(FormInfo.class))).thenReturn(1);

        FormVersion published = versionService.publish(1L);

        assertEquals(2, published.getFormVersion());
        verify(mapper).archivePublished("F1");
        verify(formInfoMapper).updateById(argThat((FormInfo f) -> Integer.valueOf(2).equals(f.getCurrentVersion())));
        verify(formCache).clearCache();
    }

    @Test
    void removeShouldThrowWhenVersionAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.remove(1L));
        assertEquals("版本不存在: 1", ex.getMessage());
    }

    @Test
    void removeShouldThrowWhenDataExists() {
        when(mapper.selectById(1L)).thenReturn(version(1L, 1, VersionStatusEnum.DRAFT.name()));
        when(formDataMapper.selectCountByEntity(any(FormData.class))).thenReturn(1L);

        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.remove(1L));
        assertEquals("该版本已产生数据实例，禁止删除", ex.getMessage());
        verify(mapper, never()).removeDraftById(1L);
    }

    @Test
    void removeShouldThrowWhenCasMissed() {
        when(mapper.selectById(1L)).thenReturn(version(1L, 1, VersionStatusEnum.DRAFT.name()));
        when(formDataMapper.selectCountByEntity(any(FormData.class))).thenReturn(0L);
        when(mapper.removeDraftById(1L)).thenReturn(0);

        ValidationException ex = assertThrows(ValidationException.class, () -> versionService.remove(1L));
        assertEquals("仅 DRAFT 版本可删除", ex.getMessage());
        verify(formFieldMapper, never()).deleteByIds(anyList());
    }

    @Test
    void removeShouldDeleteDraftAndItsFields() {
        when(mapper.selectById(1L)).thenReturn(version(1L, 3, VersionStatusEnum.DRAFT.name()));
        when(formDataMapper.selectCountByEntity(any(FormData.class))).thenReturn(0L);
        when(mapper.removeDraftById(1L)).thenReturn(1);
        when(formFieldMapper.selectByEntity(any(FormField.class))).thenReturn(List.of(field("userName")));

        Integer removed = versionService.remove(1L);

        assertEquals(1, removed);
        verify(formFieldMapper).deleteByIds(argThat((List<Long> ids) -> ids.size() == 1));
    }

    @Test
    void removeShouldSkipFieldCleanupWhenNoFields() {
        when(mapper.selectById(1L)).thenReturn(version(1L, 3, VersionStatusEnum.DRAFT.name()));
        when(formDataMapper.selectCountByEntity(any(FormData.class))).thenReturn(0L);
        when(mapper.removeDraftById(1L)).thenReturn(1);
        when(formFieldMapper.selectByEntity(any(FormField.class))).thenReturn(List.of());

        versionService.remove(1L);

        verify(formFieldMapper, never()).deleteByIds(anyList());
    }

}
