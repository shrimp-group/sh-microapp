package com.wkclz.micro.mask.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.mask.bean.entity.MdmMaskRule;
import com.wkclz.micro.mask.bean.req.MaskRuleCreateReq;
import com.wkclz.micro.mask.bean.req.MaskRuleInfoReq;
import com.wkclz.micro.mask.bean.req.MaskRulePageReq;
import com.wkclz.micro.mask.bean.req.MaskRuleUpdateReq;
import com.wkclz.micro.mask.bean.resp.MaskRulePageResp;
import com.wkclz.micro.mask.bean.resp.MaskRuleResp;
import com.wkclz.micro.mask.cache.MaskCache;
import com.wkclz.micro.mask.service.MdmMaskRuleService;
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
 * 脱敏规则 REST 层单元测试：mock Service 与缓存，验证参数转发、Resp 组装与缓存清理触发
 */
@ExtendWith(MockitoExtension.class)
class MaskRuleRestTest {

    @Mock
    private MdmMaskRuleService mdmMaskRuleService;
    @Mock
    private MaskCache maskCache;

    @InjectMocks
    private MaskRuleRest rest;

    @Test
    void maskRulePageShouldConvertRecords() {
        MdmMaskRule rule = new MdmMaskRule();
        rule.setMaskRuleCode("R001");
        PageData<MdmMaskRule> page = PageData.of(List.of(rule), 1L, 1L, 10L);
        when(mdmMaskRuleService.getMaskRulePage(any(MdmMaskRule.class))).thenReturn(page);

        R<PageData<MaskRulePageResp>> result = rest.maskRulePage(new MaskRulePageReq());

        assertNotNull(result.getData());
        assertEquals(1, result.getData().getRecords().size());
        assertEquals("R001", result.getData().getRecords().get(0).getMaskRuleCode());
    }

    @Test
    void maskRuleInfoShouldReturnRespWhenExist() {
        MdmMaskRule rule = new MdmMaskRule();
        rule.setId(1L);
        rule.setMaskRuleCode("R001");
        when(mdmMaskRuleService.selectById(1L)).thenReturn(rule);

        MaskRuleInfoReq req = new MaskRuleInfoReq();
        req.setId(1L);
        R<MaskRuleResp> result = rest.maskRuleInfo(req);

        assertNotNull(result.getData());
        assertEquals("R001", result.getData().getMaskRuleCode());
    }

    @Test
    void maskRuleInfoShouldReturnErrorWhenNotExist() {
        when(mdmMaskRuleService.selectById(1L)).thenReturn(null);

        MaskRuleInfoReq req = new MaskRuleInfoReq();
        req.setId(1L);
        R<MaskRuleResp> result = rest.maskRuleInfo(req);

        assertNull(result.getData());
    }

    @Test
    void maskRuleCreateShouldDefaultEnableFlagAndClearCache() {
        MaskRuleCreateReq req = new MaskRuleCreateReq();
        req.setMaskRuleName("手机号脱敏");
        req.setRequestMethod("GET");
        req.setRequestUri("/**");
        req.setMaskJsonPath("$.mobile");
        when(mdmMaskRuleService.create(any(MdmMaskRule.class))).thenAnswer(inv -> inv.getArgument(0));

        R<MaskRuleResp> result = rest.maskRuleCreate(req);

        assertNotNull(result.getData());
        assertEquals(1, result.getData().getEnableFlag());
        verify(maskCache).clearCache();
    }

    @Test
    void maskRuleCreateShouldKeepEnableFlagWhenPresent() {
        MaskRuleCreateReq req = new MaskRuleCreateReq();
        req.setMaskRuleName("手机号脱敏");
        req.setRequestMethod("GET");
        req.setRequestUri("/**");
        req.setMaskJsonPath("$.mobile");
        req.setEnableFlag(0);
        when(mdmMaskRuleService.create(any(MdmMaskRule.class))).thenAnswer(inv -> inv.getArgument(0));

        R<MaskRuleResp> result = rest.maskRuleCreate(req);

        assertEquals(0, result.getData().getEnableFlag());
    }

    @Test
    void maskRuleUpdateShouldClearCache() {
        MaskRuleUpdateReq req = new MaskRuleUpdateReq();
        req.setId(1L);
        req.setMaskRuleName("手机号脱敏");
        req.setRequestMethod("GET");
        req.setRequestUri("/**");
        req.setMaskJsonPath("$.mobile");
        req.setEnableFlag(0);
        when(mdmMaskRuleService.update(any(MdmMaskRule.class))).thenAnswer(inv -> inv.getArgument(0));

        R<MaskRuleResp> result = rest.maskRuleUpdate(req);

        assertNotNull(result.getData());
        assertEquals(0, result.getData().getEnableFlag());
        verify(maskCache).clearCache();
    }

    @Test
    void maskRuleUpdateShouldDefaultEnableFlagWhenAbsent() {
        MaskRuleUpdateReq req = new MaskRuleUpdateReq();
        req.setId(1L);
        req.setMaskRuleName("手机号脱敏");
        req.setRequestMethod("GET");
        req.setRequestUri("/**");
        req.setMaskJsonPath("$.mobile");
        when(mdmMaskRuleService.update(any(MdmMaskRule.class))).thenAnswer(inv -> inv.getArgument(0));

        R<MaskRuleResp> result = rest.maskRuleUpdate(req);

        assertEquals(1, result.getData().getEnableFlag());
        verify(maskCache).clearCache();
    }

    @Test
    void maskRuleRemoveShouldDeleteAndClearCache() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);
        when(mdmMaskRuleService.deleteById(1L)).thenReturn(1);

        R<Integer> result = rest.maskRuleRemove(req);

        assertEquals(1, result.getData());
        verify(maskCache).clearCache();
    }

}
