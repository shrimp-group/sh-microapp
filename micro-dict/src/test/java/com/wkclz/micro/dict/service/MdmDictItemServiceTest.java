package com.wkclz.micro.dict.service;

import com.wkclz.micro.dict.bean.dto.MdmDictDto;
import com.wkclz.micro.dict.bean.dto.MdmDictItemDto;
import com.wkclz.micro.dict.bean.entity.MdmDictItem;
import com.wkclz.micro.dict.cache.DictCache;
import com.wkclz.micro.dict.mapper.MdmDictItemMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 字典项服务单元测试：mock Mapper 与缓存，覆盖驼峰转换、空集合短路、diff 增/删/改与默认值各分支
 */
@ExtendWith(MockitoExtension.class)
class MdmDictItemServiceTest {

    @Mock
    private MdmDictItemMapper mapper;
    @Mock
    private DictCache dictCache;

    @InjectMocks
    private MdmDictItemService service;

    @BeforeEach
    void setUp() {
        // BaseService 泛型 mapper 字段 @InjectMocks 注入不了，手动注入
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    private MdmDictItem item(String dictValue, String dictLabel) {
        MdmDictItem item = new MdmDictItem();
        item.setDictType("COLOR");
        item.setDictValue(dictValue);
        item.setDictLabel(dictLabel);
        return item;
    }

    @Test
    void getDictItemListShouldPassThroughNull() {
        when(mapper.getDictItemList(null)).thenReturn(Collections.emptyList());

        service.getDictItemList(null);

        verify(mapper).getDictItemList(null);
    }

    @Test
    void getDictItemListShouldConvertCamelToUnderlineUpper() {
        when(mapper.getDictItemList("COMMON_FLAG")).thenReturn(Collections.emptyList());

        service.getDictItemList("commonFlag");

        verify(mapper).getDictItemList("COMMON_FLAG");
    }

    @Test
    void getDictItemListShouldKeepUpperUnderline() {
        when(mapper.getDictItemList("COMMON_FLAG")).thenReturn(Collections.emptyList());

        service.getDictItemList("COMMON_FLAG");

        verify(mapper).getDictItemList("COMMON_FLAG");
    }

    @Test
    void getAllDictItemShouldDelegateToMapper() {
        when(mapper.getAllDictItem()).thenReturn(List.of(new MdmDictItemDto()));

        assertEquals(1, service.getAllDictItem().size());
    }

    @Test
    void getDictItemsByDictTypesShouldReturnEmptyWhenEmpty() {
        assertTrue(service.getDictItemsByDictTypes(null).isEmpty());
        assertTrue(service.getDictItemsByDictTypes(Collections.emptyList()).isEmpty());
        verify(mapper, never()).getDictItemsByDictTypes(anyList());
    }

    @Test
    void getDictItemsByDictTypesShouldDelegateToMapper() {
        when(mapper.getDictItemsByDictTypes(List.of("COLOR"))).thenReturn(List.of(item("RED", "红色")));

        List<MdmDictItem> items = service.getDictItemsByDictTypes(List.of("COLOR"));

        assertEquals(1, items.size());
    }

    @Test
    void dictItemSaveShouldHandleNullItemsAsEmpty() {
        MdmDictDto dto = new MdmDictDto();
        dto.setDictType("COLOR");
        dto.setItems(null);
        when(mapper.selectByEntity(any(MdmDictItem.class))).thenReturn(Collections.emptyList());

        Integer modifys = service.dictItemSave(dto);

        assertEquals(0, modifys);
        assertTrue(dto.getItems().isEmpty());
        verify(mapper, never()).insertBatch(anyList());
        verify(dictCache, never()).clearCache();
    }

    @Test
    void dictItemSaveShouldApplyDefaultsAndInsertNewItems() {
        MdmDictDto dto = new MdmDictDto();
        dto.setDictType("COLOR");
        MdmDictItem newItem = new MdmDictItem();
        newItem.setDictValue("RED");
        newItem.setDictLabel("红色");
        dto.setItems(List.of(newItem));
        when(mapper.selectByEntity(any(MdmDictItem.class))).thenReturn(Collections.emptyList());
        when(mapper.insertBatch(anyList())).thenReturn(1);

        Integer modifys = service.dictItemSave(dto);

        assertEquals(1, modifys);
        // 默认值：enableFlag=1、sort=99，并回填 dictType
        assertEquals(1, newItem.getEnableFlag());
        assertEquals(99, newItem.getSort());
        assertEquals("COLOR", newItem.getDictType());
        verify(mapper).insertBatch(List.of(newItem));
        verify(dictCache).clearCache();
    }

    @Test
    void dictItemSaveShouldDeleteRemovedItems() {
        MdmDictDto dto = new MdmDictDto();
        dto.setDictType("COLOR");
        dto.setItems(Collections.emptyList());
        MdmDictItem oldItem = item("RED", "红色");
        oldItem.setId(1L);
        when(mapper.selectByEntity(any(MdmDictItem.class))).thenReturn(List.of(oldItem));
        when(mapper.deleteByIdsEntity(any(MdmDictItem.class))).thenReturn(1);

        Integer modifys = service.dictItemSave(dto);

        assertEquals(1, modifys);
        ArgumentCaptor<MdmDictItem> captor = ArgumentCaptor.forClass(MdmDictItem.class);
        verify(mapper).deleteByIdsEntity(captor.capture());
        assertEquals(List.of(1L), captor.getValue().getIds());
        verify(dictCache).clearCache();
    }

    @Test
    void dictItemSaveShouldUpdateOnlyChangedFields() {
        MdmDictDto dto = new MdmDictDto();
        dto.setDictType("COLOR");
        MdmDictItem newItem = item("RED", "红色-新");
        newItem.setDescription("新描述");
        newItem.setElType("button");
        newItem.setEnableFlag(1);
        newItem.setSort(0);
        dto.setItems(List.of(newItem));
        MdmDictItem oldItem = item("RED", "红色");
        oldItem.setElType("tag");
        oldItem.setDescription("旧描述");
        oldItem.setEnableFlag(1);
        oldItem.setSort(0);
        when(mapper.selectByEntity(any(MdmDictItem.class))).thenReturn(List.of(oldItem));

        Integer modifys = service.dictItemSave(dto);

        // label/description/elType 变化触发更新，enableFlag/sort 保持不变
        assertEquals(1, modifys);
        assertEquals("红色-新", oldItem.getDictLabel());
        assertEquals("新描述", oldItem.getDescription());
        assertEquals("button", oldItem.getElType());
        assertEquals(1, oldItem.getEnableFlag());
        assertEquals(0, oldItem.getSort());
        verify(mapper).updateByIdSelective(oldItem);
        verify(dictCache).clearCache();
    }

    @Test
    void dictItemSaveShouldSkipUpdateWhenNothingChanged() {
        MdmDictDto dto = new MdmDictDto();
        dto.setDictType("COLOR");
        MdmDictItem newItem = item("RED", "红色");
        newItem.setElType("tag");
        newItem.setDescription("描述");
        newItem.setEnableFlag(1);
        newItem.setSort(0);
        dto.setItems(List.of(newItem));
        MdmDictItem oldItem = item("RED", "红色");
        oldItem.setElType("tag");
        oldItem.setDescription("描述");
        oldItem.setEnableFlag(1);
        oldItem.setSort(0);
        when(mapper.selectByEntity(any(MdmDictItem.class))).thenReturn(List.of(oldItem));

        Integer modifys = service.dictItemSave(dto);

        assertEquals(0, modifys);
        verify(mapper, never()).updateByIdSelective(any(MdmDictItem.class));
        verify(mapper, never()).insertBatch(anyList());
        verify(dictCache, never()).clearCache();
    }

    @Test
    void dictItemSaveShouldCoverInsertUpdateDeleteTogether() {
        MdmDictDto dto = new MdmDictDto();
        dto.setDictType("COLOR");
        MdmDictItem inserted = item("BLUE", "蓝色");
        MdmDictItem updated = item("RED", "红色-新");
        MdmDictItem updatedOld = item("RED", "红色");
        MdmDictItem deletedOld = item("GREEN", "绿色");
        deletedOld.setId(2L);
        dto.setItems(List.of(inserted, updated));
        when(mapper.selectByEntity(any(MdmDictItem.class))).thenReturn(List.of(updatedOld, deletedOld));
        when(mapper.insertBatch(anyList())).thenReturn(1);
        when(mapper.deleteByIdsEntity(any(MdmDictItem.class))).thenReturn(1);

        Integer modifys = service.dictItemSave(dto);

        assertEquals(3, modifys);
        verify(mapper).insertBatch(List.of(inserted));
        verify(mapper).updateByIdSelective(updatedOld);
        verify(dictCache).clearCache();
    }

}
