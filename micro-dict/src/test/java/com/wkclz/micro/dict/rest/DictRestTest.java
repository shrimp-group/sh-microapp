package com.wkclz.micro.dict.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.dict.bean.entity.MdmDict;
import com.wkclz.micro.dict.bean.entity.MdmDictItem;
import com.wkclz.micro.dict.bean.req.DictCopyReq;
import com.wkclz.micro.dict.bean.req.DictCreateReq;
import com.wkclz.micro.dict.bean.req.DictInfoReq;
import com.wkclz.micro.dict.bean.req.DictPageReq;
import com.wkclz.micro.dict.bean.req.DictPasteReq;
import com.wkclz.micro.dict.bean.req.DictUpdateReq;
import com.wkclz.micro.dict.bean.resp.DictPageResp;
import com.wkclz.micro.dict.bean.resp.DictResp;
import com.wkclz.micro.dict.bean.dto.MdmDictDto;
import com.wkclz.micro.dict.bean.resp.DictCopyResp;
import com.wkclz.micro.dict.bean.resp.DictOptionsResp;
import com.wkclz.micro.dict.service.MdmDictService;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 字典类型 REST 层单元测试：mock Service，验证参数转发与 Resp 组装
 */
@ExtendWith(MockitoExtension.class)
class DictRestTest {

    @Mock
    private MdmDictService mdmDictService;

    @InjectMocks
    private DictRest rest;

    private MdmDict dict(Long id, String dictType) {
        MdmDict dict = new MdmDict();
        dict.setId(id);
        dict.setDictCtg("sys");
        dict.setDictType(dictType);
        dict.setDescription("描述");
        return dict;
    }

    @Test
    void dictPageShouldConvertRecords() {
        PageData<MdmDict> page = PageData.of(List.of(dict(1L, "COLOR")), 1L, 1L, 10L);
        when(mdmDictService.getDictPage(any(MdmDict.class))).thenReturn(page);

        R<PageData<DictPageResp>> result = rest.dictPage(new DictPageReq());

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("COLOR", result.getData().getRecords().get(0).getDictType());
        assertEquals(1L, result.getData().getTotal());
    }

    @Test
    void dictInfoShouldReturnRespWhenExist() {
        when(mdmDictService.selectById(1L)).thenReturn(dict(1L, "COLOR"));

        DictInfoReq req = new DictInfoReq();
        req.setId(1L);
        R<DictResp> result = rest.dictInfo(req);

        assertEquals("COLOR", result.getData().getDictType());
    }

    @Test
    void dictInfoShouldReturnErrorWhenNotExist() {
        when(mdmDictService.selectById(1L)).thenReturn(null);

        DictInfoReq req = new DictInfoReq();
        req.setId(1L);
        R<DictResp> result = rest.dictInfo(req);

        assertNull(result.getData());
    }

    @Test
    void dictCreateShouldForwardAndAssembleResp() {
        DictCreateReq req = new DictCreateReq();
        req.setDictCtg("sys");
        req.setDictType("COLOR");
        req.setDescription("描述");
        req.setSort(1);
        req.setRemark("备注");
        when(mdmDictService.dictCreate(any(MdmDict.class))).thenAnswer(inv -> inv.getArgument(0));

        R<DictResp> result = rest.dictCreate(req);

        assertEquals("COLOR", result.getData().getDictType());
        ArgumentCaptor<MdmDict> captor = ArgumentCaptor.forClass(MdmDict.class);
        verify(mdmDictService).dictCreate(captor.capture());
        assertEquals("sys", captor.getValue().getDictCtg());
        assertEquals("备注", captor.getValue().getRemark());
    }

    @Test
    void dictUpdateShouldForwardAndAssembleResp() {
        DictUpdateReq req = new DictUpdateReq();
        req.setId(1L);
        req.setDictCtg("sys");
        req.setDictType("SIZE");
        when(mdmDictService.dictUpdate(any(MdmDict.class))).thenAnswer(inv -> inv.getArgument(0));

        R<DictResp> result = rest.dictUpdate(req);

        assertEquals("SIZE", result.getData().getDictType());
    }

    @Test
    void dictRemoveShouldForwardId() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);
        when(mdmDictService.dictRemove(1L)).thenReturn(1);

        R<Integer> result = rest.dictRemove(req);

        assertEquals(1, result.getData());
    }

    @Test
    void dictCopyShouldAssembleItemsWhenPresent() {
        MdmDictDto withoutItems = new MdmDictDto();
        withoutItems.setDictType("COLOR");
        MdmDictDto withItems = new MdmDictDto();
        withItems.setDictType("SIZE");
        MdmDictItem item = new MdmDictItem();
        item.setDictType("SIZE");
        item.setDictValue("M");
        item.setDictLabel("中");
        withItems.setItems(List.of(item));
        when(mdmDictService.copy(any(MdmDictDto.class))).thenReturn(List.of(withoutItems, withItems));

        DictCopyReq req = new DictCopyReq();
        req.setDictType("COLOR");
        R<List<DictCopyResp>> result = rest.dictCopy(req);

        assertEquals(2, result.getData().size());
        assertNull(result.getData().get(0).getItems());
        assertEquals(1, result.getData().get(1).getItems().size());
        assertEquals("M", result.getData().get(1).getItems().get(0).getDictValue());
    }

    @Test
    void dictPasteShouldReturnErrorWhenListEmpty() {
        DictPasteReq nullList = new DictPasteReq();
        assertNull(rest.dictPaste(nullList).getData());

        DictPasteReq emptyList = new DictPasteReq();
        emptyList.setList(List.of());
        assertNull(rest.dictPaste(emptyList).getData());
        verify(mdmDictService, never()).paste(any());
    }

    @Test
    void dictPasteShouldForwardMappedDtos() {
        DictPasteReq.DictPasteDictItem pasteItem = new DictPasteReq.DictPasteDictItem();
        pasteItem.setDictType("COLOR");
        pasteItem.setDictValue("RED");
        pasteItem.setDictLabel("红色");
        DictPasteReq.DictPasteItem item = new DictPasteReq.DictPasteItem();
        item.setDictCtg("sys");
        item.setDictType("COLOR");
        item.setItems(List.of(pasteItem));
        DictPasteReq req = new DictPasteReq();
        req.setList(List.of(item));
        when(mdmDictService.paste(any())).thenReturn(2);

        R<Integer> result = rest.dictPaste(req);

        assertEquals(2, result.getData());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MdmDictDto>> captor = ArgumentCaptor.forClass(List.class);
        verify(mdmDictService).paste(captor.capture());
        MdmDictDto dto = captor.getValue().get(0);
        assertEquals("COLOR", dto.getDictType());
        assertEquals(1, dto.getItems().size());
        assertEquals("RED", dto.getItems().get(0).getDictValue());
    }

    @Test
    void dictPasteShouldForwardDtoWithoutItems() {
        DictPasteReq.DictPasteItem item = new DictPasteReq.DictPasteItem();
        item.setDictCtg("sys");
        item.setDictType("COLOR");
        DictPasteReq req = new DictPasteReq();
        req.setList(List.of(item));
        when(mdmDictService.paste(any())).thenReturn(0);

        rest.dictPaste(req);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<MdmDictDto>> captor = ArgumentCaptor.forClass(List.class);
        verify(mdmDictService).paste(captor.capture());
        assertNull(captor.getValue().get(0).getItems());
    }

    @Test
    void dictOptionsShouldConvertRecords() {
        when(mdmDictService.dictOptions()).thenReturn(List.of(dict(1L, "COLOR")));

        R<List<DictOptionsResp>> result = rest.dictOptions();

        assertEquals(1, result.getData().size());
        assertEquals("COLOR", result.getData().get(0).getDictType());
    }

}
