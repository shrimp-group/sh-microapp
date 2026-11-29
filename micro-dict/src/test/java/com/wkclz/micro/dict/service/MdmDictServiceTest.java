package com.wkclz.micro.dict.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.dict.bean.dto.MdmDictDto;
import com.wkclz.micro.dict.bean.dto.MdmDictItemDto;
import com.wkclz.micro.dict.bean.entity.MdmDict;
import com.wkclz.micro.dict.bean.entity.MdmDictItem;
import com.wkclz.micro.dict.cache.DictCache;
import com.wkclz.micro.dict.mapper.MdmDictItemMapper;
import com.wkclz.micro.dict.mapper.MdmDictMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.MockedStatic;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 字典类型服务单元测试：mock Mapper/子服务/缓存，覆盖 CRUD、跨环境 Copy/Paste diff 与校验异常各分支
 */
@ExtendWith(MockitoExtension.class)
class MdmDictServiceTest {

    @Mock
    private MdmDictMapper mapper;
    @Mock
    private DictCache dictCache;
    @Mock
    private MdmDictItemMapper dictItemMapper;
    @Mock
    private MdmDictItemService mdmDictItemService;

    @InjectMocks
    private MdmDictService service;

    @BeforeEach
    void setUp() {
        // BaseService 泛型 mapper 字段 @InjectMocks 注入不了，手动注入
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    private MdmDict dict(Long id, String dictType) {
        MdmDict dict = new MdmDict();
        dict.setId(id);
        dict.setDictCtg("sys");
        dict.setDictType(dictType);
        dict.setDescription("描述");
        dict.setSort(1);
        dict.setRemark("备注");
        return dict;
    }

    private MdmDictItem item(String dictType, String dictValue, String dictLabel) {
        MdmDictItem item = new MdmDictItem();
        item.setDictType(dictType);
        item.setDictValue(dictValue);
        item.setDictLabel(dictLabel);
        return item;
    }

    private MdmDictDto dictDto(String dictCtg, String dictType, List<MdmDictItem> items) {
        MdmDictDto dto = new MdmDictDto();
        dto.setDictCtg(dictCtg);
        dto.setDictType(dictType);
        dto.setDescription("描述");
        dto.setSort(1);
        dto.setRemark("备注");
        dto.setItems(items);
        return dto;
    }

    // ---------- 分页 ----------

    @Test
    void getDictPageShouldReturnPageData() {
        Page<MdmDict> page = new Page<>(1, 10);
        page.add(dict(1L, "COLOR"));
        when(mapper.getDictList(any(MdmDict.class))).thenReturn(page);

        PageData<MdmDict> result = service.getDictPage(new MdmDict());

        assertEquals(1, result.getRecords().size());
        assertEquals("COLOR", result.getRecords().get(0).getDictType());
    }

    // ---------- 创建 ----------

    @Test
    void dictCreateShouldRejectDuplicateType() {
        when(mapper.selectCountByEntity(any(MdmDict.class))).thenReturn(1L);

        MdmDict entity = dict(null, "COLOR");
        ValidationException ex = assertThrows(ValidationException.class, () -> service.dictCreate(entity));
        assertEquals("COLOR 已存在，不可重复", ex.getMessage());
        verify(mapper, never()).insert(any(MdmDict.class));
    }

    @Test
    void dictCreateShouldResetIdInsertAndClearCache() {
        when(mapper.selectCountByEntity(any(MdmDict.class))).thenReturn(0L);

        MdmDict entity = dict(5L, "COLOR");
        MdmDict result = service.dictCreate(entity);

        assertEquals(entity, result);
        assertNull(entity.getId());
        verify(mapper).insert(entity);
        verify(dictCache).clearCache();
    }

    // ---------- 修改 ----------

    @Test
    void dictUpdateShouldThrowWhenNotExist() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.dictUpdate(dict(1L, "COLOR")));
        assertEquals("数据不存在", ex.getMessage());
    }

    @Test
    void dictUpdateShouldThrowWhenTypeDuplicatedByOtherRow() {
        when(mapper.selectById(1L)).thenReturn(dict(1L, "COLOR"));
        when(mapper.selectOneByEntity(any(MdmDict.class))).thenReturn(dict(2L, "SIZE"));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.dictUpdate(dict(1L, "SIZE")));
        assertEquals("SIZE 已存在，不可重复", ex.getMessage());
        verify(mapper, never()).updateById(any(MdmDict.class));
    }

    @Test
    void dictUpdateShouldUpdateWhenTypeUnchanged() {
        when(mapper.selectById(1L)).thenReturn(dict(1L, "COLOR"));
        when(mapper.selectOneByEntity(any(MdmDict.class))).thenReturn(dict(1L, "COLOR"));

        service.dictUpdate(dict(1L, "COLOR"));

        verify(mapper).updateById(any(MdmDict.class));
        verify(dictItemMapper, never()).updateDictTypeBatch(any(), any());
        verify(dictCache).clearCache();
    }

    @Test
    void dictUpdateShouldSyncItemsWhenTypeChanged() {
        when(mapper.selectById(1L)).thenReturn(dict(1L, "COLOR"));
        when(mapper.selectOneByEntity(any(MdmDict.class))).thenReturn(null);

        service.dictUpdate(dict(1L, "SIZE"));

        verify(dictItemMapper).updateDictTypeBatch("COLOR", "SIZE");
        verify(mapper).updateById(any(MdmDict.class));
        verify(dictCache).clearCache();
    }

    // ---------- 删除 ----------

    @Test
    void dictRemoveShouldThrowWhenNotExist() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.dictRemove(1L));
        assertEquals("数据不存在", ex.getMessage());
    }

    @Test
    void dictRemoveShouldThrowWhenItemsExist() {
        when(mapper.selectById(1L)).thenReturn(dict(1L, "COLOR"));
        when(mdmDictItemService.selectCountByEntity(any(MdmDictItem.class))).thenReturn(2L);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.dictRemove(1L));
        assertEquals("请先删除字典枚举，再删除字典", ex.getMessage());
    }

    @Test
    void dictRemoveShouldDeleteAndClearCache() {
        when(mapper.selectById(1L)).thenReturn(dict(1L, "COLOR"));
        when(mdmDictItemService.selectCountByEntity(any(MdmDictItem.class))).thenReturn(0L);
        when(mapper.deleteByIdEntity(any(MdmDict.class))).thenReturn(1);

        Integer result = service.dictRemove(1L);

        assertEquals(1, result);
        verify(dictCache).clearCache();
    }

    // ---------- 复制导出 ----------

    @Test
    void copyShouldCollectDictTypesAndGroupItems() {
        MdmDictDto dto = new MdmDictDto();
        dto.setDictType("COLOR");
        dto.setDictTypes(List.of("SIZE"));

        MdmDictDto colorDict = new MdmDictDto();
        colorDict.setDictType("COLOR");
        MdmDictDto otherDict = new MdmDictDto();
        otherDict.setDictType("OTHER");
        when(mapper.dicts4Copy(any(MdmDictDto.class))).thenReturn(new java.util.ArrayList<>(List.of(colorDict, otherDict)));
        when(dictItemMapper.dictItems4Copy(any(MdmDictItemDto.class)))
                .thenReturn(List.of(item("COLOR", "RED", "红色")));

        List<MdmDictDto> result = service.copy(dto);

        ArgumentCaptor<MdmDictDto> paramCaptor = ArgumentCaptor.forClass(MdmDictDto.class);
        verify(mapper).dicts4Copy(paramCaptor.capture());
        assertEquals(List.of("COLOR", "SIZE"), paramCaptor.getValue().getDictTypes());
        assertEquals(2, result.size());
        assertEquals(1, result.get(0).getItems().size());
        // 无匹配字典项的字典 items 为 null
        assertNull(result.get(1).getItems());
    }

    @Test
    void copyShouldNotSetDictTypesWhenBothEmpty() {
        MdmDictDto dto = new MdmDictDto();
        when(mapper.dicts4Copy(any(MdmDictDto.class))).thenReturn(Collections.emptyList());
        when(dictItemMapper.dictItems4Copy(any(MdmDictItemDto.class))).thenReturn(Collections.emptyList());

        List<MdmDictDto> result = service.copy(dto);

        assertTrue(result.isEmpty());
        ArgumentCaptor<MdmDictDto> paramCaptor = ArgumentCaptor.forClass(MdmDictDto.class);
        verify(mapper).dicts4Copy(paramCaptor.capture());
        assertNull(paramCaptor.getValue().getDictTypes());
    }

    // ---------- 粘贴导入：校验 ----------

    @Test
    void pasteShouldReturnZeroWhenEmpty() {
        assertEquals(0, service.paste(Collections.emptyList()));
        verify(mapper, never()).dicts4Update(any(MdmDictDto.class));
    }

    @Test
    void pasteShouldThrowWhenDictCtgMissing() {
        List<MdmDictDto> dtos = List.of(dictDto(" ", "COLOR", List.of(item("COLOR", "RED", "红色"))));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.paste(dtos));
        assertEquals("数据中缺少 dictCtg", ex.getMessage());
    }

    @Test
    void pasteShouldThrowWhenDictTypeMissing() {
        List<MdmDictDto> dtos = List.of(dictDto("sys", " ", List.of(item("COLOR", "RED", "红色"))));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.paste(dtos));
        assertEquals("数据中缺少 dictType", ex.getMessage());
    }

    @Test
    void pasteShouldThrowWhenItemsMissing() {
        List<MdmDictDto> dtos = List.of(dictDto("sys", "COLOR", null));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.paste(dtos));
        assertEquals("数据中缺少 items", ex.getMessage());
    }

    @Test
    void pasteShouldThrowWhenItemDictTypeMissing() {
        List<MdmDictDto> dtos = List.of(dictDto("sys", "COLOR", List.of(item(null, "RED", "红色"))));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.paste(dtos));
        assertEquals("数据中缺少 dictType", ex.getMessage());
    }

    @Test
    void pasteShouldThrowWhenItemDictValueMissing() {
        List<MdmDictDto> dtos = List.of(dictDto("sys", "COLOR", List.of(item("COLOR", " ", "红色"))));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.paste(dtos));
        assertEquals("数据中缺少 dictValue", ex.getMessage());
    }

    @Test
    void pasteShouldThrowWhenItemDictLabelMissing() {
        List<MdmDictDto> dtos = List.of(dictDto("sys", "COLOR", List.of(item("COLOR", "RED", null))));

        ValidationException ex = assertThrows(ValidationException.class, () -> service.paste(dtos));
        assertEquals("数据中缺少 dictLabel", ex.getMessage());
    }

    // ---------- 粘贴导入：diff ----------

    @Test
    void pasteShouldInsertNewDictWithDefaultsAndAnonymousUser() {
        MdmDictItem newItem = item("SIZE", "P", "小号");
        MdmDictDto incoming = dictDto("sys", "SIZE", List.of(newItem));
        incoming.setSort(null);
        incoming.setDescription(null);
        incoming.setRemark(null);
        List<MdmDictDto> dtos = List.of(incoming);
        when(mapper.dicts4Update(any(MdmDictDto.class))).thenReturn(Collections.emptyList());
        when(dictItemMapper.dictItems4Update(any(MdmDictItemDto.class))).thenReturn(Collections.emptyList());
        when(mapper.insertBatch(anyList())).thenReturn(1);
        when(dictItemMapper.insertBatch(anyList())).thenReturn(1);

        Integer count = service.paste(dtos);

        assertEquals(2, count);
        ArgumentCaptor<List<MdmDict>> dictCaptor = ArgumentCaptor.forClass(List.class);
        verify(mapper).insertBatch(dictCaptor.capture());
        MdmDict insertedDict = dictCaptor.getValue().get(0);
        // 默认值：sort=0；登录态为空时回退 anonymous
        assertEquals(0, insertedDict.getSort());
        assertEquals("anonymous", insertedDict.getCreateBy());
        assertEquals("anonymous", insertedDict.getUpdateBy());

        ArgumentCaptor<List<MdmDictItem>> itemCaptor = ArgumentCaptor.forClass(List.class);
        verify(dictItemMapper).insertBatch(itemCaptor.capture());
        MdmDictItem insertedItem = itemCaptor.getValue().get(0);
        assertEquals(1, insertedItem.getEnableFlag());
        assertEquals(0, insertedItem.getSort());
        assertEquals("anonymous", insertedItem.getCreateBy());
        verify(dictCache).clearCache();
    }

    @Test
    void pasteShouldUpdateExistingDictWhenFieldsDiffer() {
        MdmDictItem incomingItem = item("COLOR", "RED", "红色");
        MdmDictDto incoming = dictDto("sys-new", "COLOR", List.of(incomingItem));
        incoming.setDescription("新描述");
        incoming.setSort(2);
        incoming.setRemark("新备注");
        MdmDictDto existing = dictDto("sys", "COLOR", null);
        existing.setDescription("旧描述");
        // 存量字典项 enableFlag/sort 为 null，导入默认值 1/0 与之不同，同样触发更新
        MdmDictItem existingItem = item("COLOR", "RED", "红色");
        when(mapper.dicts4Update(any(MdmDictDto.class))).thenReturn(List.of(existing));
        when(dictItemMapper.dictItems4Update(any(MdmDictItemDto.class))).thenReturn(List.of(existingItem));

        Integer count = service.paste(List.of(incoming));

        // 字典更新 1 条 + 字典项更新 1 条（按 diff 条数计数）
        assertEquals(2, count);
        assertEquals("sys-new", existing.getDictCtg());
        assertEquals("新描述", existing.getDescription());
        assertEquals(2, existing.getSort());
        assertEquals("新备注", existing.getRemark());
        assertEquals(1, existingItem.getEnableFlag());
        assertEquals(0, existingItem.getSort());
        verify(mapper, never()).insertBatch(anyList());
        verify(dictItemMapper, never()).insertBatch(anyList());
        verify(dictItemMapper).updateByIdSelective(existingItem);
        verify(dictCache).clearCache();
    }

    @Test
    void pasteShouldDoNothingWhenAllFieldsEqual() {
        MdmDictDto incoming = dictDto("sys", "COLOR", List.of(item("COLOR", "RED", "红色")));
        incoming.setDescription("描述");
        incoming.setRemark("备注");
        MdmDictDto existing = dictDto("sys", "COLOR", null);
        existing.setDescription("描述");
        MdmDictItem existingItem = item("COLOR", "RED", "红色");
        existingItem.setElType("tag");
        existingItem.setDescription("描述");
        existingItem.setEnableFlag(1);
        existingItem.setSort(1);
        existingItem.setRemark("备注");
        MdmDictItem incomingItem = item("COLOR", "RED", "红色");
        incomingItem.setElType("tag");
        incomingItem.setDescription("描述");
        incomingItem.setEnableFlag(1);
        incomingItem.setSort(1);
        incomingItem.setRemark("备注");
        incoming.setItems(List.of(incomingItem));
        when(mapper.dicts4Update(any(MdmDictDto.class))).thenReturn(List.of(existing));
        when(dictItemMapper.dictItems4Update(any(MdmDictItemDto.class))).thenReturn(List.of(existingItem));

        Integer count = service.paste(List.of(incoming));

        assertEquals(0, count);
        verify(mapper, never()).insertBatch(anyList());
        verify(dictItemMapper, never()).insertBatch(anyList());
        verify(mapper, never()).updateByIdSelective(any(MdmDict.class));
        verify(dictItemMapper, never()).updateByIdSelective(any(MdmDictItem.class));
        // 无变更仍会清缓存保持一致性
        verify(dictCache).clearCache();
    }

    @Test
    void pasteShouldUpdateExistingItemWhenFieldsDiffer() {
        MdmDictDto incoming = dictDto("sys", "COLOR", null);
        MdmDictItem incomingItem = item("COLOR", "RED", "红色-新");
        incomingItem.setElType("button");
        incomingItem.setDescription("新项描述");
        incomingItem.setEnableFlag(0);
        incomingItem.setSort(9);
        incomingItem.setRemark("新项备注");
        incoming.setItems(List.of(incomingItem));
        MdmDictDto existing = dictDto("sys", "COLOR", null);
        existing.setDescription("描述");
        MdmDictItem existingItem = item("COLOR", "RED", "红色");
        when(mapper.dicts4Update(any(MdmDictDto.class))).thenReturn(List.of(existing));
        when(dictItemMapper.dictItems4Update(any(MdmDictItemDto.class))).thenReturn(List.of(existingItem));
        when(dictItemMapper.updateByIdSelective(any(MdmDictItem.class))).thenReturn(1);

        Integer count = service.paste(List.of(incoming));

        assertEquals(1, count);
        assertEquals("红色-新", existingItem.getDictLabel());
        assertEquals("button", existingItem.getElType());
        assertEquals("新项描述", existingItem.getDescription());
        assertEquals(0, existingItem.getEnableFlag());
        assertEquals(9, existingItem.getSort());
        assertEquals("新项备注", existingItem.getRemark());
        verify(dictCache).clearCache();
    }

    @Test
    void pasteShouldCountMixedChangesWithLoginUser() {
        // 存量：COLOR 字典 + RED 项；导入：COLOR 字典更新 + RED 项更新 + BLUE 项新增 + GENRE 字典新增
        MdmDictDto existingDict = dictDto("sys", "COLOR", null);
        MdmDictItem existingItem = item("COLOR", "RED", "红色");

        MdmDictItem updatedItem = item("COLOR", "RED", "红色-新");
        MdmDictItem newItem = item("COLOR", "BLUE", "蓝色");
        MdmDictDto updatedDict = dictDto("sys-new", "COLOR", List.of(updatedItem, newItem));
        updatedDict.setDescription("新描述");
        MdmDictDto newDict = dictDto("sys", "GENRE", List.of(item("GENRE", "COMEDY", "喜剧")));

        when(mapper.dicts4Update(any(MdmDictDto.class))).thenReturn(List.of(existingDict));
        when(dictItemMapper.dictItems4Update(any(MdmDictItemDto.class))).thenReturn(List.of(existingItem));
        when(mapper.insertBatch(anyList())).thenReturn(1);
        when(dictItemMapper.insertBatch(anyList())).thenReturn(1);
        when(mapper.updateByIdSelective(any(MdmDict.class))).thenReturn(1);
        when(dictItemMapper.updateByIdSelective(any(MdmDictItem.class))).thenReturn(1);

        try (MockedStatic<IdentityContext> identityContext = mockStatic(IdentityContext.class)) {
            identityContext.when(IdentityContext::getUserCode).thenReturn("U001");
            Integer count = service.paste(List.of(updatedDict, newDict));
            assertEquals(4, count);
            verify(mapper, times(1)).insertBatch(anyList());
            verify(dictItemMapper, times(1)).insertBatch(anyList());
        }
        verify(dictCache).clearCache();
    }

    // ---------- 选项 ----------

    @Test
    void dictOptionsShouldDelegateToMapper() {
        when(mapper.dictOptions()).thenReturn(List.of(dict(1L, "COLOR")));

        List<MdmDict> options = service.dictOptions();

        assertEquals(1, options.size());
    }

}
