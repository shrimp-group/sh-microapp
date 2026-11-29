package com.wkclz.micro.form.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.dto.MdmFormDto;
import com.wkclz.micro.form.bean.entity.MdmForm;
import com.wkclz.micro.form.bean.entity.MdmFormItem;
import com.wkclz.micro.form.mapper.MdmFormItemMapper;
import com.wkclz.micro.form.mapper.MdmFormMapper;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 表单服务单元测试（mock Mapper/RedisIdGenerator）
 * 覆盖：分页、详情（不存在异常）、创建（编码生成/输入项批量）、修改 diff（增/改/删）、
 * 删除、选项列表、通用表单详情与唯一性校验
 * <p>
 * mapper 字段声明在 BaseService 父类（泛型字段），@InjectMocks 无法注入，改为手动反射注入
 */
@ExtendWith(MockitoExtension.class)
class MdmFormServiceTest {

    @Mock
    private MdmFormMapper mapper;
    @Mock
    private MdmFormItemMapper mdmFormItemMapper;
    @Mock
    private RedisIdGenerator redisIdGenerator;

    private MdmFormService formService;

    @BeforeEach
    void setUp() {
        formService = new MdmFormService();
        ReflectionTestUtils.setField(formService, "mapper", mapper);
        ReflectionTestUtils.setField(formService, "mdmFormMapper", mapper);
        ReflectionTestUtils.setField(formService, "mdmFormItemMapper", mdmFormItemMapper);
        ReflectionTestUtils.setField(formService, "redisIdGenerator", redisIdGenerator);
    }

    private MdmFormItem item(String itemCode) {
        MdmFormItem item = new MdmFormItem();
        item.setItemCode(itemCode);
        return item;
    }

    @Test
    void getFormPageShouldReturnPageData() {
        Page<MdmFormDto> page = new Page<>(1, 10);
        page.add(new MdmFormDto());
        page.setTotal(1);
        when(mapper.getFormList(any(MdmFormDto.class))).thenReturn(page);

        PageData<MdmFormDto> result = formService.getFormPage(new MdmFormDto());

        assertEquals(1, result.getRecords().size());
        assertEquals(1L, result.getTotal());
    }

    @Test
    void getFormInfoShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        MdmForm param = new MdmForm();
        param.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> formService.getFormInfo(param));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void getFormInfoShouldReturnWithItems() {
        MdmForm entity = new MdmForm();
        entity.setId(1L);
        entity.setFormCode("F1");
        when(mapper.selectById(1L)).thenReturn(entity);
        when(mdmFormItemMapper.selectByEntity(any(MdmFormItem.class))).thenReturn(List.of(item("I1")));

        MdmForm param = new MdmForm();
        param.setId(1L);
        MdmFormDto dto = formService.getFormInfo(param);

        assertEquals("F1", dto.getFormCode());
        assertEquals(1, dto.getItems().size());
    }

    @Test
    void createShouldGenerateFormCodeWhenBlank() {
        when(redisIdGenerator.generateIdWithPrefix("form_")).thenReturn("form_1");

        MdmFormDto dto = new MdmFormDto();
        dto.setFormName("表单");

        MdmForm result = formService.create(dto);

        assertEquals("form_1", result.getFormCode());
        verify(mapper).insert(result);
        verify(mdmFormItemMapper, never()).insertBatch(anyList());
    }

    @Test
    void createShouldSaveItemsWhenPresent() {
        when(redisIdGenerator.generateIdWithPrefix("form_item_")).thenReturn("form_item_1");

        MdmFormItem newItem = item(null);
        MdmFormDto dto = new MdmFormDto();
        dto.setFormCode("F1");
        dto.setItems(new ArrayList<>(List.of(newItem)));

        formService.create(dto);

        assertEquals("form_item_1", newItem.getItemCode());
        verify(mdmFormItemMapper).insertBatch(dto.getItems());
    }

    @Test
    void duplicateCheckShouldPassWhenNoRecordOrSameId() {
        // 第一次查无记录直接通过；第二次查到同 id 记录，视为本人数据，通过
        MdmForm existed = new MdmForm();
        existed.setId(9L);
        when(mapper.selectOneByEntity(any(MdmForm.class))).thenReturn(null, existed);

        MdmFormDto dto = new MdmFormDto();
        dto.setFormCode("F1");
        formService.create(dto);

        MdmFormDto dto2 = new MdmFormDto();
        dto2.setId(9L);
        dto2.setFormCode("F1");
        formService.create(dto2);
    }

    @Test
    void duplicateCheckShouldThrowWhenCodeTaken() {
        MdmForm existed = new MdmForm();
        existed.setId(1L);
        when(mapper.selectOneByEntity(any(MdmForm.class))).thenReturn(existed);

        MdmFormDto dto = new MdmFormDto();
        dto.setId(2L);
        dto.setFormCode("F1");
        ValidationException ex = assertThrows(ValidationException.class, () -> formService.create(dto));
        assertEquals(ResultCode.RECORD_DUPLICATE.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        MdmFormDto dto = new MdmFormDto();
        dto.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> formService.update(dto));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldDiffInsertUpdateDelete() {
        // 旧输入项：A1 全字段有值（将被修改），B2 将被删除
        MdmFormItem oldA = new MdmFormItem();
        oldA.setItemCode("A1");
        oldA.setItemGroup("g1");
        oldA.setInputType("input");
        oldA.setFieldType("string");
        oldA.setItemName("userName");
        oldA.setLabel("用户名");
        oldA.setMin(1);
        oldA.setMax(10);
        oldA.setMinLength(1);
        oldA.setMaxLength(10);
        oldA.setPlaceholder("p");
        oldA.setRequired(1);
        oldA.setDefaultValue("d");
        oldA.setRules("r");
        oldA.setClearable(0);
        oldA.setSort(1);
        oldA.setRemark("rm");
        oldA.setId(10L);
        MdmFormItem oldB = new MdmFormItem();
        oldB.setItemCode("B2");
        oldB.setId(11L);
        when(mapper.selectById(1L)).thenReturn(new MdmForm());
        when(mapper.selectOneByEntity(any(MdmForm.class))).thenReturn(null);
        when(mdmFormItemMapper.selectByEntity(any(MdmFormItem.class))).thenReturn(List.of(oldA, oldB));
        when(mdmFormItemMapper.insertBatch(anyList())).thenReturn(1);
        when(mdmFormItemMapper.updateById(any(MdmFormItem.class))).thenReturn(1);
        when(mdmFormItemMapper.deleteByIds(anyList())).thenReturn(1);

        // 新输入项：无编码（新增） + A1 全字段更新（触发全部修改分支）
        MdmFormItem insertItem = item("");
        MdmFormItem updateItem = new MdmFormItem();
        updateItem.setItemCode("A1");
        updateItem.setItemGroup("g2");
        updateItem.setInputType("select");
        updateItem.setFieldType("int");
        updateItem.setItemName("orderNo");
        updateItem.setLabel("订单号");
        updateItem.setMin(0);
        updateItem.setMax(20);
        updateItem.setMinLength(2);
        updateItem.setMaxLength(30);
        updateItem.setPlaceholder("ph2");
        updateItem.setRequired(0);
        updateItem.setDefaultValue("d2");
        updateItem.setRules("r2");
        updateItem.setClearable(1);
        updateItem.setSort(2);
        updateItem.setRemark("rm2");
        MdmFormDto dto = new MdmFormDto();
        dto.setId(1L);
        dto.setFormCode("F1");
        dto.setItems(List.of(insertItem, updateItem));

        MdmForm result = formService.update(dto);

        assertNotNull(result);
        assertEquals("orderNo", oldA.getItemName());
        assertEquals("g2", oldA.getItemGroup());
        assertEquals("rm2", oldA.getRemark());
        verify(mdmFormItemMapper).insertBatch(List.of(insertItem));
        verify(mdmFormItemMapper).updateById(oldA);
        verify(mdmFormItemMapper).deleteByIds(List.of(11L));
    }

    @Test
    void updateShouldSkipWhenItemsUnchanged() {
        // 新旧输入项全字段一致，diff 结果为空，不触发任何写操作
        MdmFormItem oldA = new MdmFormItem();
        oldA.setItemCode("A1");
        oldA.setItemGroup("g1");
        oldA.setInputType("input");
        oldA.setFieldType("string");
        oldA.setItemName("userName");
        oldA.setLabel("用户名");
        oldA.setMin(1);
        oldA.setMax(10);
        oldA.setMinLength(1);
        oldA.setMaxLength(10);
        oldA.setPlaceholder("p");
        oldA.setRequired(1);
        oldA.setDefaultValue("d");
        oldA.setRules("r");
        oldA.setClearable(0);
        oldA.setSort(1);
        oldA.setRemark("rm");
        oldA.setId(10L);
        when(mapper.selectById(1L)).thenReturn(new MdmForm());
        when(mapper.selectOneByEntity(any(MdmForm.class))).thenReturn(null);
        when(mdmFormItemMapper.selectByEntity(any(MdmFormItem.class))).thenReturn(List.of(oldA));

        MdmFormItem sameItem = new MdmFormItem();
        sameItem.setItemCode("A1");
        sameItem.setItemGroup("g1");
        sameItem.setInputType("input");
        sameItem.setFieldType("string");
        sameItem.setItemName("userName");
        sameItem.setLabel("用户名");
        sameItem.setMin(1);
        sameItem.setMax(10);
        sameItem.setMinLength(1);
        sameItem.setMaxLength(10);
        sameItem.setPlaceholder("p");
        sameItem.setRequired(1);
        sameItem.setDefaultValue("d");
        sameItem.setRules("r");
        sameItem.setClearable(0);
        sameItem.setSort(1);
        sameItem.setRemark("rm");
        MdmFormDto dto = new MdmFormDto();
        dto.setId(1L);
        dto.setFormCode("F1");
        dto.setItems(List.of(sameItem));

        formService.update(dto);

        verify(mdmFormItemMapper, never()).insertBatch(anyList());
        verify(mdmFormItemMapper, never()).updateById(any(MdmFormItem.class));
        verify(mdmFormItemMapper, never()).deleteByIds(anyList());
    }

    @Test
    void customRemoveShouldThrowWhenAbsent() {
        when(mapper.selectById(1L)).thenReturn(null);

        MdmForm param = new MdmForm();
        param.setId(1L);
        ValidationException ex = assertThrows(ValidationException.class, () -> formService.customRemove(param));
        assertEquals("数据不存在，或无权限操作!", ex.getMessage());
    }

    @Test
    void customRemoveShouldRemoveItemsThenForm() {
        MdmForm entity = new MdmForm();
        entity.setId(1L);
        entity.setFormCode("F1");
        when(mapper.selectById(1L)).thenReturn(entity);
        when(mdmFormItemMapper.selectByEntity(any(MdmFormItem.class))).thenReturn(List.of(item("I1")));
        when(mapper.deleteById(1L)).thenReturn(1);

        MdmForm param = new MdmForm();
        param.setId(1L);
        Integer removed = formService.customRemove(param);

        assertEquals(1, removed);
        verify(mdmFormItemMapper).deleteByIds(anyList());
    }

    @Test
    void getFormOptionsShouldDelegate() {
        List<MdmForm> options = List.of(new MdmForm());
        when(mapper.getFormOptions()).thenReturn(options);

        assertSame(options, formService.getFormOptions());
    }

    @Test
    void getCustomFormDetailShouldThrowWhenAbsent() {
        when(mapper.getCustomFormInfo("F1")).thenReturn(null);

        MdmForm param = new MdmForm();
        param.setFormCode("F1");
        ValidationException ex = assertThrows(ValidationException.class, () -> formService.getCustomFormDetail(param));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void getCustomFormDetailShouldReturnWithItems() {
        MdmFormDto dto = new MdmFormDto();
        dto.setFormCode("F1");
        when(mapper.getCustomFormInfo("F1")).thenReturn(dto);
        when(mdmFormItemMapper.getCustomFormItemList("F1")).thenReturn(List.of(item("I1")));

        MdmForm param = new MdmForm();
        param.setFormCode("F1");
        MdmFormDto result = formService.getCustomFormDetail(param);

        assertEquals("I1", result.getItems().get(0).getItemCode());
        assertEquals(1, result.getItems().size());
    }

}
