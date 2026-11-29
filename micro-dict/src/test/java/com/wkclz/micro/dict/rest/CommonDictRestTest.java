package com.wkclz.micro.dict.rest;

import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.dict.bean.entity.MdmDictItem;
import com.wkclz.micro.dict.bean.req.CommonDictListReq;
import com.wkclz.micro.dict.bean.req.CommonDictsListReq;
import com.wkclz.micro.dict.bean.resp.DictItemResp;
import com.wkclz.micro.dict.service.MdmDictItemService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公共字典 REST 层单元测试：mock Service，覆盖驼峰转换、逗号分隔清洗去重、上限校验与分组组装
 */
@ExtendWith(MockitoExtension.class)
class CommonDictRestTest {

    @Mock
    private MdmDictItemService mdmDictItemService;

    @InjectMocks
    private CommonDictRest rest;

    private MdmDictItem item(String dictType, String dictValue, String dictLabel) {
        MdmDictItem item = new MdmDictItem();
        item.setDictType(dictType);
        item.setDictValue(dictValue);
        item.setDictLabel(dictLabel);
        return item;
    }

    @Test
    void commonDictListShouldConvertCamelToUnderlineUpper() {
        when(mdmDictItemService.getDictItemsByDictTypes(anyList())).thenReturn(List.of(item("COMMON_FLAG", "Y", "是")));

        CommonDictListReq req = new CommonDictListReq();
        req.setDictType("commonFlag");
        R<List<DictItemResp>> result = rest.commonDictList(req);

        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(mdmDictItemService).getDictItemsByDictTypes(captor.capture());
        assertEquals(List.of("COMMON_FLAG"), captor.getValue());
        assertEquals(1, result.getData().size());
        assertEquals("Y", result.getData().get(0).getDictValue());
    }

    @Test
    void commonDictListShouldKeepUpperUnderline() {
        when(mdmDictItemService.getDictItemsByDictTypes(anyList())).thenReturn(List.of());

        CommonDictListReq req = new CommonDictListReq();
        req.setDictType("COMMON_FLAG");
        rest.commonDictList(req);

        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(mdmDictItemService).getDictItemsByDictTypes(captor.capture());
        assertEquals(List.of("COMMON_FLAG"), captor.getValue());
    }

    @Test
    void commonDictsListShouldCleanSplitAndGroup() {
        when(mdmDictItemService.getDictItemsByDictTypes(anyList()))
                .thenReturn(List.of(item("COLOR", "RED", "红色"), item("SIZE", "M", "中")));

        CommonDictsListReq req = new CommonDictsListReq();
        req.setDictType(" color , SIZE ,color,,");
        R<Map<String, List<DictItemResp>>> result = rest.commonDictsList(req);

        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(mdmDictItemService).getDictItemsByDictTypes(captor.capture());
        // trim + 大写 + 去重 + 过滤空白
        assertEquals(List.of("COLOR", "SIZE"), captor.getValue());
        assertEquals(2, result.getData().size());
        assertEquals("RED", result.getData().get("COLOR").get(0).getDictValue());
    }

    @Test
    void commonDictsListShouldRejectOverMaxTypes() {
        String dictTypes = IntStream.rangeClosed(0, 50)
                .mapToObj(i -> "TYPE" + i)
                .collect(Collectors.joining(","));
        CommonDictsListReq req = new CommonDictsListReq();
        req.setDictType(dictTypes);

        ValidationException ex = assertThrows(ValidationException.class, () -> rest.commonDictsList(req));
        assertEquals("dictType 数量不能超过 50", ex.getMessage());
    }

}
