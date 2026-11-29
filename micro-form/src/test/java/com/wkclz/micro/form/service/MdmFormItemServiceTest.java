package com.wkclz.micro.form.service;

import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.entity.MdmFormItem;
import com.wkclz.micro.form.mapper.MdmFormItemMapper;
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
 * 表单输入项服务单元测试：创建/修改 + 唯一性校验（编码为空跳过、查无记录、同 id、重复）
 */
@ExtendWith(MockitoExtension.class)
class MdmFormItemServiceTest {

    @Mock
    private MdmFormItemMapper mapper;

    private MdmFormItemService itemService;

    @BeforeEach
    void setUp() {
        itemService = new MdmFormItemService();
        ReflectionTestUtils.setField(itemService, "mapper", mapper);
    }

    private MdmFormItem item(Long id, String formCode, String itemCode) {
        MdmFormItem item = new MdmFormItem();
        item.setId(id);
        item.setFormCode(formCode);
        item.setItemCode(itemCode);
        return item;
    }

    @Test
    void createShouldSkipDuplicateCheckWhenCodeBlank() {
        MdmFormItem entity = item(null, null, null);

        MdmFormItem result = itemService.create(entity);

        assertNotNull(result);
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldPassWhenNoDuplicate() {
        when(mapper.selectOneByEntity(any(MdmFormItem.class))).thenReturn(null);

        MdmFormItem entity = item(null, "F1", "I1");
        itemService.create(entity);

        verify(mapper).insert(entity);
    }

    @Test
    void createShouldPassWhenSameId() {
        MdmFormItem existed = item(5L, "F1", "I1");
        when(mapper.selectOneByEntity(any(MdmFormItem.class))).thenReturn(existed);

        MdmFormItem entity = item(5L, "F1", "I1");
        itemService.create(entity);

        verify(mapper).insert(entity);
    }

    @Test
    void createShouldThrowWhenDuplicate() {
        MdmFormItem existed = item(1L, "F1", "I1");
        when(mapper.selectOneByEntity(any(MdmFormItem.class))).thenReturn(existed);

        MdmFormItem entity = item(2L, "F1", "I1");
        ValidationException ex = assertThrows(ValidationException.class, () -> itemService.create(entity));
        assertEquals(ResultCode.RECORD_DUPLICATE.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        MdmFormItem entity = item(1L, "F1", "I1");
        ValidationException ex = assertThrows(ValidationException.class, () -> itemService.update(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldCopyNonNullAndSelectiveUpdate() {
        // entity 未设置 formCode/itemCode，唯一性校验跳过
        MdmFormItem oldEntity = item(1L, "F1", "I1");
        when(mapper.selectById(1L)).thenReturn(oldEntity);

        MdmFormItem entity = item(1L, null, null);
        entity.setLabel("新标签");
        MdmFormItem result = itemService.update(entity);

        assertEquals("新标签", result.getLabel());
        assertEquals("F1", result.getFormCode());
        verify(mapper).updateByIdSelective(oldEntity);
    }

}
