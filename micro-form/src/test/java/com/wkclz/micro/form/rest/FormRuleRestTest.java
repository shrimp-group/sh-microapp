package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.dto.MdmFormRuleDto;
import com.wkclz.micro.form.bean.entity.MdmFormRule;
import com.wkclz.micro.form.bean.req.MdmFormRuleCreateReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleInfoReq;
import com.wkclz.micro.form.bean.req.MdmFormRulePageReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleUpdateReq;
import com.wkclz.micro.form.bean.resp.MdmFormRuleResp;
import com.wkclz.micro.form.cache.FormRuleCache;
import com.wkclz.micro.form.service.MdmFormRuleService;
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
class FormRuleRestTest {

    @Mock
    private FormRuleCache formRuleCache;
    @Mock
    private MdmFormRuleService mdmFormRuleService;

    @InjectMocks
    private FormRuleRest formRuleRest;

    @Test
    void mdmFormRulePageShouldConvertToResp() {
        PageData<MdmFormRuleDto> page = PageData.of(List.of(new MdmFormRuleDto()), 1L);
        when(mdmFormRuleService.customPage(any(MdmFormRuleDto.class))).thenReturn(page);

        R<PageData<MdmFormRuleResp>> result = formRuleRest.mdmFormRulePage(new MdmFormRulePageReq());

        assertEquals(1, result.getData().getRecords().size());
    }

    @Test
    void mdmFormRuleInfoShouldReturnErrorWhenAbsent() {
        when(mdmFormRuleService.selectById(1L)).thenReturn(null);

        MdmFormRuleInfoReq req = new MdmFormRuleInfoReq();
        req.setId(1L);
        R<MdmFormRuleResp> result = formRuleRest.mdmFormRuleInfo(req);

        assertEquals("id is error", result.getMsg());
    }

    @Test
    void mdmFormRuleInfoShouldReturnRespWhenPresent() {
        MdmFormRule entity = new MdmFormRule();
        entity.setFormRuleCode("R1");
        when(mdmFormRuleService.selectById(1L)).thenReturn(entity);

        MdmFormRuleInfoReq req = new MdmFormRuleInfoReq();
        req.setId(1L);
        R<MdmFormRuleResp> result = formRuleRest.mdmFormRuleInfo(req);

        assertEquals("R1", result.getData().getFormRuleCode());
    }

    @Test
    void mdmFormRuleCreateShouldClearCache() {
        MdmFormRule created = new MdmFormRule();
        created.setFormRuleCode("R1");
        when(mdmFormRuleService.create(any(MdmFormRule.class))).thenReturn(created);

        MdmFormRuleCreateReq req = new MdmFormRuleCreateReq();
        R<MdmFormRuleResp> result = formRuleRest.mdmFormRuleCreate(req);

        assertNotNull(result.getData());
        verify(formRuleCache).clearCache();
    }

    @Test
    void mdmFormRuleUpdateShouldClearCache() {
        MdmFormRule updated = new MdmFormRule();
        updated.setFormRuleCode("R1");
        when(mdmFormRuleService.update(any(MdmFormRule.class))).thenReturn(updated);

        MdmFormRuleUpdateReq req = new MdmFormRuleUpdateReq();
        req.setId(1L);
        R<MdmFormRuleResp> result = formRuleRest.mdmFormRuleUpdate(req);

        assertEquals("R1", result.getData().getFormRuleCode());
        verify(formRuleCache).clearCache();
    }

    @Test
    void mdmFormRuleRemoveShouldClearCache() {
        when(mdmFormRuleService.customRemove(any(MdmFormRule.class))).thenReturn(1);

        RemoveReq req = new RemoveReq();
        req.setId(1L);
        R<Integer> result = formRuleRest.mdmFormRuleRemove(req);

        assertEquals(1, result.getData());
        verify(formRuleCache).clearCache();
    }

}
