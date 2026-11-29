package com.wkclz.micro.dict.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.dict.bean.dto.MdmDictDto;
import com.wkclz.micro.dict.bean.entity.MdmDictItem;
import com.wkclz.micro.dict.bean.req.DictItemListReq;
import com.wkclz.micro.dict.bean.req.DictItemSaveReq;
import com.wkclz.micro.dict.bean.resp.DictItemResp;
import com.wkclz.micro.dict.service.MdmDictItemService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 字典项 REST 层单元测试：mock Service，验证参数转发与 Dto 组装（items 空/非空两分支）
 */
@ExtendWith(MockitoExtension.class)
class DictItemRestTest {

    @Mock
    private MdmDictItemService mdmDictItemService;

    @InjectMocks
    private DictItemRest rest;

    @Test
    void dictItemListShouldConvertRecords() {
        MdmDictItem item = new MdmDictItem();
        item.setDictType("COLOR");
        item.setDictValue("RED");
        item.setDictLabel("红色");
        when(mdmDictItemService.getDictItemList("COLOR")).thenReturn(List.of(item));

        DictItemListReq req = new DictItemListReq();
        req.setDictType("COLOR");
        R<List<DictItemResp>> result = rest.dictItemList(req);

        assertEquals(1, result.getData().size());
        assertEquals("RED", result.getData().get(0).getDictValue());
        assertEquals("红色", result.getData().get(0).getDictLabel());
    }

    @Test
    void dictItemSaveShouldBuildEmptyItemsWhenReqItemsNull() {
        DictItemSaveReq req = new DictItemSaveReq();
        req.setDictType("COLOR");
        when(mdmDictItemService.dictItemSave(any(MdmDictDto.class))).thenReturn(0);

        R<Integer> result = rest.dictItemSave(req);

        assertEquals(0, result.getData());
        ArgumentCaptor<MdmDictDto> captor = ArgumentCaptor.forClass(MdmDictDto.class);
        verify(mdmDictItemService).dictItemSave(captor.capture());
        assertEquals("COLOR", captor.getValue().getDictType());
        assertTrue(captor.getValue().getItems().isEmpty());
    }

    @Test
    void dictItemSaveShouldCopyItemsWhenPresent() {
        DictItemSaveReq.DictItemSaveItem saveItem = new DictItemSaveReq.DictItemSaveItem();
        saveItem.setDictValue("RED");
        saveItem.setDictLabel("红色");
        saveItem.setElType("tag");
        saveItem.setDescription("描述");
        saveItem.setEnableFlag(0);
        saveItem.setSort(2);
        DictItemSaveReq req = new DictItemSaveReq();
        req.setDictType("COLOR");
        req.setItems(List.of(saveItem));
        when(mdmDictItemService.dictItemSave(any(MdmDictDto.class))).thenReturn(1);

        R<Integer> result = rest.dictItemSave(req);

        assertEquals(1, result.getData());
        ArgumentCaptor<MdmDictDto> captor = ArgumentCaptor.forClass(MdmDictDto.class);
        verify(mdmDictItemService).dictItemSave(captor.capture());
        List<MdmDictItem> items = captor.getValue().getItems();
        assertEquals(1, items.size());
        assertEquals("RED", items.get(0).getDictValue());
        assertEquals("红色", items.get(0).getDictLabel());
        assertEquals("tag", items.get(0).getElType());
        assertEquals(0, items.get(0).getEnableFlag());
        assertEquals(2, items.get(0).getSort());
    }

}
