package com.wkclz.micro.rmcheck.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.rmcheck.bean.dto.RmCheckRuleDto;
import com.wkclz.micro.rmcheck.bean.entity.RmCheckRule;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleCreateReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleInfoReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRulePageReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleUpdateReq;
import com.wkclz.micro.rmcheck.bean.resp.RmCheckRulePageResp;
import com.wkclz.micro.rmcheck.bean.resp.RmCheckRuleResp;
import com.wkclz.micro.rmcheck.service.RmCheckRuleService;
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
 * 删除检查规则 REST 层单元测试：mock Service，验证参数转发与 Resp 组装
 */
@ExtendWith(MockitoExtension.class)
class RmCheckRuleRestTest {

    @Mock
    private RmCheckRuleService rmCheckRuleService;

    @InjectMocks
    private RmCheckRuleRest rest;

    @Test
    void rmCheckRulePageShouldConvertRecords() {
        RmCheckRuleDto dto = new RmCheckRuleDto();
        dto.setRuleCode("R001");
        dto.setTableName("rm_user");
        when(rmCheckRuleService.getRmCheckRulePage(any(RmCheckRuleDto.class)))
                .thenReturn(PageData.of(List.of(dto), 1L, 1L, 10L));

        R<PageData<RmCheckRulePageResp>> result = rest.rmCheckRulePage(new RmCheckRulePageReq());

        assertNotNull(result.getData());
        assertEquals(1, result.getData().getRecords().size());
        assertEquals("R001", result.getData().getRecords().get(0).getRuleCode());
    }

    @Test
    void rmCheckRuleInfoShouldReturnRespWhenExist() {
        RmCheckRule rule = new RmCheckRule();
        rule.setId(1L);
        rule.setRuleCode("R001");
        when(rmCheckRuleService.selectById(1L)).thenReturn(rule);

        RmCheckRuleInfoReq req = new RmCheckRuleInfoReq();
        req.setId(1L);
        R<RmCheckRuleResp> result = rest.rmCheckRuleInfo(req);

        assertNotNull(result.getData());
        assertEquals("R001", result.getData().getRuleCode());
    }

    @Test
    void rmCheckRuleInfoShouldReturnErrorWhenNotExist() {
        when(rmCheckRuleService.selectById(1L)).thenReturn(null);

        RmCheckRuleInfoReq req = new RmCheckRuleInfoReq();
        req.setId(1L);
        R<RmCheckRuleResp> result = rest.rmCheckRuleInfo(req);

        assertNull(result.getData());
    }

    @Test
    void rmCheckRuleCreateShouldDefaultEnableFlag() {
        RmCheckRuleCreateReq req = new RmCheckRuleCreateReq();
        req.setTableName("rm_user");
        req.setColumnName("user_name");
        when(rmCheckRuleService.create(any(RmCheckRule.class))).thenAnswer(inv -> inv.getArgument(0));

        R<RmCheckRuleResp> result = rest.rmCheckRuleCreate(req);

        assertNotNull(result.getData());
        assertEquals(1, result.getData().getEnableFlag());
    }

    @Test
    void rmCheckRuleCreateShouldKeepEnableFlagWhenPresent() {
        RmCheckRuleCreateReq req = new RmCheckRuleCreateReq();
        req.setTableName("rm_user");
        req.setColumnName("user_name");
        req.setEnableFlag(0);
        when(rmCheckRuleService.create(any(RmCheckRule.class))).thenAnswer(inv -> inv.getArgument(0));

        R<RmCheckRuleResp> result = rest.rmCheckRuleCreate(req);

        assertEquals(0, result.getData().getEnableFlag());
    }

    @Test
    void rmCheckRuleUpdateShouldDefaultEnableFlagWhenAbsent() {
        RmCheckRuleUpdateReq req = new RmCheckRuleUpdateReq();
        req.setId(1L);
        req.setTableName("rm_user");
        req.setColumnName("user_name");
        when(rmCheckRuleService.update(any(RmCheckRule.class))).thenAnswer(inv -> inv.getArgument(0));

        R<RmCheckRuleResp> result = rest.rmCheckRuleUpdate(req);

        assertNotNull(result.getData());
        assertEquals(1, result.getData().getEnableFlag());
    }

    @Test
    void rmCheckRuleUpdateShouldKeepEnableFlagWhenPresent() {
        RmCheckRuleUpdateReq req = new RmCheckRuleUpdateReq();
        req.setId(1L);
        req.setTableName("rm_user");
        req.setColumnName("user_name");
        req.setEnableFlag(0);
        when(rmCheckRuleService.update(any(RmCheckRule.class))).thenAnswer(inv -> inv.getArgument(0));

        R<RmCheckRuleResp> result = rest.rmCheckRuleUpdate(req);

        assertEquals(0, result.getData().getEnableFlag());
    }

    @Test
    void rmCheckRuleRemoveShouldDelegate() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);
        when(rmCheckRuleService.customRemove(any(RmCheckRule.class))).thenReturn(1);

        R<Integer> result = rest.rmCheckRuleRemove(req);

        assertEquals(1, result.getData());
        verify(rmCheckRuleService).customRemove(any(RmCheckRule.class));
    }

}
