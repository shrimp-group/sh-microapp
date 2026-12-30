package com.wkclz.micro.validate.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.validate.bean.dto.ValidateRuleDto;
import com.wkclz.micro.validate.bean.entity.ValidateRule;
import com.wkclz.micro.validate.bean.req.ValidateRuleCreateReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleInfoReq;
import com.wkclz.micro.validate.bean.req.ValidateRulePageReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleUpdateReq;
import com.wkclz.micro.validate.bean.resp.ValidateRuleResp;
import com.wkclz.micro.validate.cache.ValidateRuleCache;
import com.wkclz.micro.validate.service.ValidateRuleService;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 表单校验规则 REST 单元测试：分页/详情（存在与不存在）/创建/修改/删除后的缓存刷新
 */
@ExtendWith(MockitoExtension.class)
class ValidateRuleRestTest {

    @Mock
    private ValidateRuleCache validateRuleCache;
    @Mock
    private ValidateRuleService validateRuleService;

    @InjectMocks
    private ValidateRuleRest validateRuleRest;

    @Test
    void validateRulePageShouldConvertToResp() {
        PageData<ValidateRuleDto> page = PageData.of(List.of(new ValidateRuleDto()), 1L);
        when(validateRuleService.customPage(any(ValidateRuleDto.class))).thenReturn(page);

        R<PageData<ValidateRuleResp>> result = validateRuleRest.validateRulePage(new ValidateRulePageReq());

        assertEquals(1, result.getData().getRecords().size());
    }

    @Test
    void validateRuleInfoShouldReturnErrorWhenAbsent() {
        when(validateRuleService.selectById(1L)).thenReturn(null);

        ValidateRuleInfoReq req = new ValidateRuleInfoReq();
        req.setId(1L);
        R<ValidateRuleResp> result = validateRuleRest.validateRuleInfo(req);

        assertEquals("id is error", result.getMsg());
    }

    @Test
    void validateRuleInfoShouldReturnRespWhenPresent() {
        ValidateRule entity = new ValidateRule();
        entity.setFormRuleCode("R1");
        when(validateRuleService.selectById(1L)).thenReturn(entity);

        ValidateRuleInfoReq req = new ValidateRuleInfoReq();
        req.setId(1L);
        R<ValidateRuleResp> result = validateRuleRest.validateRuleInfo(req);

        assertEquals("R1", result.getData().getFormRuleCode());
    }

    @Test
    void validateRuleCreateShouldClearCache() {
        ValidateRule created = new ValidateRule();
        created.setFormRuleCode("R1");
        when(validateRuleService.create(any(ValidateRule.class))).thenReturn(created);

        ValidateRuleCreateReq req = new ValidateRuleCreateReq();
        R<ValidateRuleResp> result = validateRuleRest.validateRuleCreate(req);

        assertNotNull(result.getData());
        verify(validateRuleCache).clearCache();
    }

    @Test
    void validateRuleUpdateShouldClearCache() {
        ValidateRule updated = new ValidateRule();
        updated.setFormRuleCode("R1");
        when(validateRuleService.update(any(ValidateRule.class))).thenReturn(updated);

        ValidateRuleUpdateReq req = new ValidateRuleUpdateReq();
        req.setId(1L);
        R<ValidateRuleResp> result = validateRuleRest.validateRuleUpdate(req);

        assertEquals("R1", result.getData().getFormRuleCode());
        verify(validateRuleCache).clearCache();
    }

    @Test
    void validateRuleRemoveShouldClearCache() {
        when(validateRuleService.customRemove(any(ValidateRule.class))).thenReturn(1);

        RemoveReq req = new RemoveReq();
        req.setId(1L);
        R<Integer> result = validateRuleRest.validateRuleRemove(req);

        assertEquals(1, result.getData());
        verify(validateRuleCache).clearCache();
    }

}
