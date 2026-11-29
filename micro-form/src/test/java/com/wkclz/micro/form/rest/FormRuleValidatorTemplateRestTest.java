package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.entity.MdmFormRuleValidatorTemplate;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorTemplateCreateReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorTemplateInfoReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorTemplatePageReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorTemplateUpdateReq;
import com.wkclz.micro.form.bean.resp.MdmFormRuleValidatorTemplateResp;
import com.wkclz.micro.form.service.MdmFormRuleValidatorTemplateService;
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
 * 表单校验规则模板 REST 单元测试：分页/详情（存在与不存在）/创建/修改/删除
 */
@ExtendWith(MockitoExtension.class)
class FormRuleValidatorTemplateRestTest {

    @Mock
    private MdmFormRuleValidatorTemplateService mdmFormRuleValidatorTemplateService;

    @InjectMocks
    private FormRuleValidatorTemplateRest templateRest;

    @Test
    void pageShouldConvertToResp() {
        PageData<MdmFormRuleValidatorTemplate> page = PageData.of(List.of(new MdmFormRuleValidatorTemplate()), 1L);
        when(mdmFormRuleValidatorTemplateService.getValidatorTemplatePage(any(MdmFormRuleValidatorTemplate.class)))
                .thenReturn(page);

        R<PageData<MdmFormRuleValidatorTemplateResp>> result =
                templateRest.mdmFormRuleValidatorTemplatePage(new MdmFormRuleValidatorTemplatePageReq());

        assertEquals(1, result.getData().getRecords().size());
    }

    @Test
    void infoShouldReturnErrorWhenAbsent() {
        when(mdmFormRuleValidatorTemplateService.selectById(1L)).thenReturn(null);

        MdmFormRuleValidatorTemplateInfoReq req = new MdmFormRuleValidatorTemplateInfoReq();
        req.setId(1L);
        R<MdmFormRuleValidatorTemplateResp> result = templateRest.mdmFormRuleValidatorTemplateInfo(req);

        assertEquals("id is error", result.getMsg());
    }

    @Test
    void infoShouldReturnRespWhenPresent() {
        MdmFormRuleValidatorTemplate entity = new MdmFormRuleValidatorTemplate();
        entity.setTemplateCode("T1");
        when(mdmFormRuleValidatorTemplateService.selectById(1L)).thenReturn(entity);

        MdmFormRuleValidatorTemplateInfoReq req = new MdmFormRuleValidatorTemplateInfoReq();
        req.setId(1L);
        R<MdmFormRuleValidatorTemplateResp> result = templateRest.mdmFormRuleValidatorTemplateInfo(req);

        assertEquals("T1", result.getData().getTemplateCode());
    }

    @Test
    void createShouldConvertResp() {
        MdmFormRuleValidatorTemplate created = new MdmFormRuleValidatorTemplate();
        created.setTemplateCode("T1");
        when(mdmFormRuleValidatorTemplateService.create(any(MdmFormRuleValidatorTemplate.class))).thenReturn(created);

        MdmFormRuleValidatorTemplateCreateReq req = new MdmFormRuleValidatorTemplateCreateReq();
        R<MdmFormRuleValidatorTemplateResp> result = templateRest.mdmFormRuleValidatorTemplateCreate(req);

        assertNotNull(result.getData());
        assertEquals("T1", result.getData().getTemplateCode());
    }

    @Test
    void updateShouldConvertResp() {
        MdmFormRuleValidatorTemplate updated = new MdmFormRuleValidatorTemplate();
        updated.setTemplateCode("T1");
        when(mdmFormRuleValidatorTemplateService.update(any(MdmFormRuleValidatorTemplate.class))).thenReturn(updated);

        MdmFormRuleValidatorTemplateUpdateReq req = new MdmFormRuleValidatorTemplateUpdateReq();
        req.setId(1L);
        R<MdmFormRuleValidatorTemplateResp> result = templateRest.mdmFormRuleValidatorTemplateUpdate(req);

        assertEquals("T1", result.getData().getTemplateCode());
    }

    @Test
    void removeShouldDelegateDeleteById() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        R<Integer> result = templateRest.mdmFormRuleValidatorTemplateRemove(req);

        assertEquals(1, result.getData());
        verify(mdmFormRuleValidatorTemplateService).deleteById(1L);
    }

}
