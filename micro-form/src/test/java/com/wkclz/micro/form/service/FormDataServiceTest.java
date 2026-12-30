package com.wkclz.micro.form.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.dto.FormCacheDto;
import com.wkclz.micro.form.bean.dto.FormDataDto;
import com.wkclz.micro.form.bean.entity.FormData;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.cache.FormCache;
import com.wkclz.micro.form.mapper.FormDataMapper;
import com.wkclz.micro.form.mapper.FormFieldMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据实例服务单元测试：提交（发布缓存判定/权威校验 fail-fast/JSON 入库绑定版本）、分页（formCode 必选）、详情、删除
 */
@ExtendWith(MockitoExtension.class)
class FormDataServiceTest {

    @Mock
    private FormDataMapper mapper;
    @Mock
    private FormCache formCache;
    @Mock
    private FormFieldMapper formFieldMapper;

    private FormDataService dataService;

    @BeforeEach
    void setUp() {
        dataService = new FormDataService();
        ReflectionTestUtils.setField(dataService, "mapper", mapper);
        ReflectionTestUtils.setField(dataService, "formCache", formCache);
        ReflectionTestUtils.setField(dataService, "formFieldMapper", formFieldMapper);
    }

    private FormField field(String fieldCode, String fieldType) {
        FormField field = new FormField();
        field.setFieldCode(fieldCode);
        field.setFieldType(fieldType);
        field.setLabel(fieldCode);
        return field;
    }

    private FormCacheDto cacheDto(List<FormField> fields) {
        FormCacheDto dto = new FormCacheDto();
        dto.setVersion(2);
        dto.setFields(fields);
        return dto;
    }

    private void stubInsertAssignId(long id) {
        doAnswer(invocation -> {
            FormData entity = invocation.getArgument(0);
            entity.setId(id);
            return 1;
        }).when(mapper).insert(any(FormData.class));
    }

    @Test
    void submitShouldRejectBlankFormCode() {
        ValidationException ex = assertThrows(ValidationException.class, () -> dataService.submit(" ", Map.of()));
        assertEquals("表单编码不能为空", ex.getMessage());
    }

    @Test
    void submitShouldRejectWhenCacheMissed() {
        when(formCache.getPublishedForm("F404")).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> dataService.submit("F404", Map.of()));
        assertEquals("表单不存在、已停用或无已发布版本: F404", ex.getMessage());
    }

    @Test
    void submitShouldRejectValidationError() {
        // required 字段缺失 → fail-fast 抛出首个校验错误，不产生数据记录
        FormField nameField = field("userName", "INPUT");
        nameField.setRequired(1);
        when(formCache.getPublishedForm("F1")).thenReturn(cacheDto(List.of(nameField)));

        ValidationException ex = assertThrows(ValidationException.class, () -> dataService.submit("F1", new HashMap<>()));
        assertEquals("【userName】不能为空", ex.getMessage());
        verify(mapper, never()).insert(any(FormData.class));
    }

    @Test
    void submitShouldBindPublishedVersionAndSerializeJson() {
        stubInsertAssignId(100L);
        when(formCache.getPublishedForm("F1")).thenReturn(cacheDto(List.of(field("userName", "INPUT"), field("age", "NUMBER"))));

        Long id = dataService.submit("F1", Map.of("userName", "张三", "age", 18));

        assertEquals(100L, id);
        verify(mapper).insert(argThat((FormData entity) -> "F1".equals(entity.getFormCode())
            && Integer.valueOf(2).equals(entity.getFormVersion())
            && entity.getDataJson().contains("\"userName\":\"张三\"")
            && entity.getDataJson().contains("\"age\":18")));
    }

    @Test
    void submitShouldSerializeNullDataAsEmptyJson() {
        stubInsertAssignId(1L);
        // 无字段集（校验直通）且 data 为 null：按空对象序列化入库
        when(formCache.getPublishedForm("F1")).thenReturn(cacheDto(List.of()));

        dataService.submit("F1", null);

        verify(mapper).insert(argThat((FormData entity) -> "{}".equals(entity.getDataJson())));
    }

    @Test
    void submitShouldFallbackEmptyJsonWhenSerializeFailed() {
        stubInsertAssignId(1L);
        when(formCache.getPublishedForm("F1")).thenReturn(cacheDto(List.of()));
        // getter 抛异常的 bean 无法被 Jackson 序列化，JsonUtils 回退 "{}" 后仍可入库
        Map<String, Object> data = new HashMap<>();
        data.put("broken", new BrokenBean());

        dataService.submit("F1", data);

        verify(mapper).insert(argThat((FormData entity) -> "{}".equals(entity.getDataJson())));
    }

    /** getter 抛异常的不可序列化 bean（触发 JsonUtils.toJson 失败回退分支） */
    static class BrokenBean {
        public String getValue() {
            throw new IllegalStateException("boom");
        }
    }

    @Test
    void getDataPageShouldRejectBlankFormCode() {
        ValidationException ex = assertThrows(ValidationException.class, () -> dataService.getDataPage(new FormDataDto()));
        assertEquals("表单编码不能为空", ex.getMessage());
    }

    @Test
    void getDataPageShouldReturnPageData() {
        Page<FormData> page = new Page<>(1, 10);
        page.add(new FormData());
        page.setTotal(1);
        when(mapper.selectFormDataList(any(FormDataDto.class))).thenReturn(page);

        FormDataDto dto = new FormDataDto();
        dto.setFormCode("F1");
        PageData<FormData> result = dataService.getDataPage(dto);

        assertEquals(1, result.getRecords().size());
    }

    @Test
    void getDataInfoShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> dataService.getDataInfo(1L));
        assertEquals("数据实例不存在: 1", ex.getMessage());
    }

    @Test
    void getDataInfoShouldReturnDetailWithFields() {
        FormData data = new FormData();
        data.setId(1L);
        data.setFormCode("F1");
        data.setFormVersion(2);
        when(mapper.selectById(1L)).thenReturn(data);
        when(formFieldMapper.selectByEntity(any(FormField.class))).thenReturn(List.of(field("userName", "INPUT")));

        FormDataService.DataDetail detail = dataService.getDataInfo(1L);

        assertEquals(2, detail.data().getFormVersion());
        assertEquals(1, detail.fields().size());
    }

    @Test
    void removeDataShouldDelegate() {
        when(mapper.deleteById(1L)).thenReturn(1);

        assertEquals(1, dataService.removeData(1L));
        verify(mapper).deleteById(1L);
    }

}
