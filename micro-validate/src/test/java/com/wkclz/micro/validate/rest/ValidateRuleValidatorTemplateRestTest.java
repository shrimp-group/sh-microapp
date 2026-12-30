package com.wkclz.micro.validate.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.validate.bean.entity.ValidateRuleValidatorTemplate;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorTemplateCreateReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorTemplateInfoReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorTemplatePageReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorTemplateUpdateReq;
import com.wkclz.micro.validate.bean.resp.ValidateRuleValidatorTemplateResp;
import com.wkclz.micro.validate.service.ValidateRuleValidatorTemplateService;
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
class ValidateRuleValidatorTemplateRestTest {

    @Mock
    private ValidateRuleValidatorTemplateService validateRuleValidatorTemplateService;

    @InjectMocks
    private ValidateRuleValidatorTemplateRest templateRest;

    @Test
    void pageShouldConvertToResp() {
        PageData<ValidateRuleValidatorTemplate> page = PageData.of(List.of(new ValidateRuleValidatorTemplate()), 1L);
        when(validateRuleValidatorTemplateService.getValidatorTemplatePage(any(ValidateRuleValidatorTemplate.class)))
                .thenReturn(page);

        R<PageData<ValidateRuleValidatorTemplateResp>> result =
                templateRest.validateRuleValidatorTemplatePage(new ValidateRuleValidatorTemplatePageReq());

        assertEquals(1, result.getData().getRecords().size());
    }

    @Test
    void infoShouldReturnErrorWhenAbsent() {
        when(validateRuleValidatorTemplateService.selectById(1L)).thenReturn(null);

        ValidateRuleValidatorTemplateInfoReq req = new ValidateRuleValidatorTemplateInfoReq();
        req.setId(1L);
        R<ValidateRuleValidatorTemplateResp> result = templateRest.validateRuleValidatorTemplateInfo(req);

        assertEquals("id is error", result.getMsg());
    }

    @Test
    void infoShouldReturnRespWhenPresent() {
        ValidateRuleValidatorTemplate entity = new ValidateRuleValidatorTemplate();
        entity.setTemplateCode("T1");
        when(validateRuleValidatorTemplateService.selectById(1L)).thenReturn(entity);

        ValidateRuleValidatorTemplateInfoReq req = new ValidateRuleValidatorTemplateInfoReq();
        req.setId(1L);
        R<ValidateRuleValidatorTemplateResp> result = templateRest.validateRuleValidatorTemplateInfo(req);

        assertEquals("T1", result.getData().getTemplateCode());
    }

    @Test
    void createShouldConvertResp() {
        ValidateRuleValidatorTemplate created = new ValidateRuleValidatorTemplate();
        created.setTemplateCode("T1");
        when(validateRuleValidatorTemplateService.create(any(ValidateRuleValidatorTemplate.class))).thenReturn(created);

        ValidateRuleValidatorTemplateCreateReq req = new ValidateRuleValidatorTemplateCreateReq();
        R<ValidateRuleValidatorTemplateResp> result = templateRest.validateRuleValidatorTemplateCreate(req);

        assertNotNull(result.getData());
        assertEquals("T1", result.getData().getTemplateCode());
    }

    @Test
    void updateShouldConvertResp() {
        ValidateRuleValidatorTemplate updated = new ValidateRuleValidatorTemplate();
        updated.setTemplateCode("T1");
        when(validateRuleValidatorTemplateService.update(any(ValidateRuleValidatorTemplate.class))).thenReturn(updated);

        ValidateRuleValidatorTemplateUpdateReq req = new ValidateRuleValidatorTemplateUpdateReq();
        req.setId(1L);
        R<ValidateRuleValidatorTemplateResp> result = templateRest.validateRuleValidatorTemplateUpdate(req);

        assertEquals("T1", result.getData().getTemplateCode());
    }

    @Test
    void removeShouldDelegateDeleteById() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        R<Integer> result = templateRest.validateRuleValidatorTemplateRemove(req);

        assertEquals(1, result.getData());
        verify(validateRuleValidatorTemplateService).deleteById(1L);
    }

}
