package com.wkclz.micro.rmcheck.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.rmcheck.bean.dto.RmCheckRuleItemDto;
import com.wkclz.micro.rmcheck.bean.entity.RmCheckRuleItem;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleItemCreateReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleItemInfoReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleItemListReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleItemUpdateReq;
import com.wkclz.micro.rmcheck.bean.resp.RmCheckRuleItemResp;
import com.wkclz.micro.rmcheck.service.RmCheckRuleItemService;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 删除检查规则检查项 REST 层单元测试：mock Service，验证参数转发与 Resp 组装
 */
@ExtendWith(MockitoExtension.class)
class RmCheckRuleItemRestTest {

    @Mock
    private RmCheckRuleItemService rmCheckRuleItemService;

    @InjectMocks
    private RmCheckRuleItemRest rest;

    @Test
    void rmCheckRuleItemListShouldConvertRecords() {
        RmCheckRuleItemDto dto = new RmCheckRuleItemDto();
        dto.setRuleCode("R001");
        dto.setCheckTableName("rm_dict_item");
        when(rmCheckRuleItemService.getRmCheckRuleItemList(any(RmCheckRuleItemDto.class)))
                .thenReturn(List.of(dto));

        RmCheckRuleItemListReq req = new RmCheckRuleItemListReq();
        req.setRuleCode("R001");
        R<List<RmCheckRuleItemResp>> result = rest.rmCheckRuleItemList(req);

        assertNotNull(result.getData());
        assertEquals(1, result.getData().size());
        assertEquals("R001", result.getData().get(0).getRuleCode());
    }

    @Test
    void rmCheckRuleItemInfoShouldReturnRespWhenExist() {
        RmCheckRuleItem item = new RmCheckRuleItem();
        item.setId(1L);
        item.setRuleCode("R001");
        when(rmCheckRuleItemService.selectById(1L)).thenReturn(item);

        RmCheckRuleItemInfoReq req = new RmCheckRuleItemInfoReq();
        req.setId(1L);
        R<RmCheckRuleItemResp> result = rest.rmCheckRuleItemInfo(req);

        assertNotNull(result.getData());
        assertEquals("R001", result.getData().getRuleCode());
    }

    @Test
    void rmCheckRuleItemInfoShouldReturnErrorWhenNotExist() {
        when(rmCheckRuleItemService.selectById(1L)).thenReturn(null);

        RmCheckRuleItemInfoReq req = new RmCheckRuleItemInfoReq();
        req.setId(1L);
        R<RmCheckRuleItemResp> result = rest.rmCheckRuleItemInfo(req);

        assertNull(result.getData());
    }

    @Test
    void rmCheckRuleItemCreateShouldDefaultEnableFlag() {
        RmCheckRuleItemCreateReq req = new RmCheckRuleItemCreateReq();
        req.setRuleCode("R001");
        req.setCheckTableName("rm_dict_item");
        req.setCheckColumnName("dict_code");
        when(rmCheckRuleItemService.create(any(RmCheckRuleItem.class))).thenAnswer(inv -> inv.getArgument(0));

        R<RmCheckRuleItemResp> result = rest.rmCheckRuleItemCreate(req);

        assertNotNull(result.getData());
        assertEquals(1, result.getData().getEnableFlag());
    }

    @Test
    void rmCheckRuleItemCreateShouldKeepEnableFlagWhenPresent() {
        RmCheckRuleItemCreateReq req = new RmCheckRuleItemCreateReq();
        req.setRuleCode("R001");
        req.setCheckTableName("rm_dict_item");
        req.setCheckColumnName("dict_code");
        req.setEnableFlag(0);
        when(rmCheckRuleItemService.create(any(RmCheckRuleItem.class))).thenAnswer(inv -> inv.getArgument(0));

        R<RmCheckRuleItemResp> result = rest.rmCheckRuleItemCreate(req);

        assertEquals(0, result.getData().getEnableFlag());
    }

    @Test
    void rmCheckRuleItemUpdateShouldDefaultEnableFlagWhenAbsent() {
        RmCheckRuleItemUpdateReq req = new RmCheckRuleItemUpdateReq();
        req.setId(1L);
        req.setRuleCode("R001");
        req.setCheckTableName("rm_dict_item");
        req.setCheckColumnName("dict_code");
        when(rmCheckRuleItemService.update(any(RmCheckRuleItem.class))).thenAnswer(inv -> inv.getArgument(0));

        R<RmCheckRuleItemResp> result = rest.rmCheckRuleItemUpdate(req);

        assertNotNull(result.getData());
        assertEquals(1, result.getData().getEnableFlag());
    }

    @Test
    void rmCheckRuleItemUpdateShouldKeepEnableFlagWhenPresent() {
        RmCheckRuleItemUpdateReq req = new RmCheckRuleItemUpdateReq();
        req.setId(1L);
        req.setRuleCode("R001");
        req.setCheckTableName("rm_dict_item");
        req.setCheckColumnName("dict_code");
        req.setEnableFlag(0);
        when(rmCheckRuleItemService.update(any(RmCheckRuleItem.class))).thenAnswer(inv -> inv.getArgument(0));

        R<RmCheckRuleItemResp> result = rest.rmCheckRuleItemUpdate(req);

        assertEquals(0, result.getData().getEnableFlag());
    }

    @Test
    void rmCheckRuleItemRemoveShouldDelegate() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        R<Integer> result = rest.rmCheckRuleItemRemove(req);

        assertEquals(1, result.getData());
        verify(rmCheckRuleItemService).deleteById(any(RmCheckRuleItem.class));
    }

}
