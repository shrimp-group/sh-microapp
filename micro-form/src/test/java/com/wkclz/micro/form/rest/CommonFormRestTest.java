package com.wkclz.micro.form.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.dto.MdmFormDto;
import com.wkclz.micro.form.bean.entity.MdmFormItem;
import com.wkclz.micro.form.bean.req.CommonFormInfoReq;
import com.wkclz.micro.form.bean.req.CommonFormListReq;
import com.wkclz.micro.form.bean.req.CommonFormRuleReq;
import com.wkclz.micro.form.bean.resp.CommonFormResp;
import com.wkclz.micro.form.bean.resp.CommonFormRuleResp;
import com.wkclz.micro.form.bean.dto.MdmFormRuleFieldValidatorDto;
import com.wkclz.micro.form.bean.entity.MdmForm;
import com.wkclz.micro.form.service.MdmFormRuleFieldValidatorService;
import com.wkclz.micro.form.service.MdmFormService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 通用表单/通用表单验证规则 REST 单元测试：选项列表、详情（含/不含输入项）、规则清单
 */
@ExtendWith(MockitoExtension.class)
class CommonFormRestTest {

    @Mock
    private MdmFormService mdmFormService;
    @Mock
    private MdmFormRuleFieldValidatorService mdmFormRuleFieldValidatorService;

    @InjectMocks
    private CommonFormRest commonFormRest;

    @InjectMocks
    private CommonFormRuleRest commonFormRuleRest;

    @Test
    void commonFormListShouldConvertToResp() {
        MdmForm form = new MdmForm();
        form.setFormCode("F1");
        form.setFormName("表单一");
        when(mdmFormService.getFormOptions()).thenReturn(List.of(form));

        R<List<CommonFormResp>> result = commonFormRest.commonFormList(new CommonFormListReq());

        assertEquals(1, result.getData().size());
        assertEquals("F1", result.getData().get(0).getFormCode());
    }

    @Test
    void commonFormInfoShouldConvertWithItems() {
        MdmFormDto dto = new MdmFormDto();
        dto.setFormCode("F1");
        MdmFormItem item = new MdmFormItem();
        item.setItemCode("I1");
        dto.setItems(List.of(item));
        when(mdmFormService.getCustomFormDetail(any(MdmForm.class))).thenReturn(dto);

        CommonFormInfoReq req = new CommonFormInfoReq();
        req.setFormCode("F1");
        R<CommonFormResp> result = commonFormRest.commonFormInfo(req);

        assertEquals("F1", result.getData().getFormCode());
        assertEquals("I1", result.getData().getItems().get(0).getItemCode());
    }

    @Test
    void commonFormInfoShouldConvertWhenItemsAbsent() {
        MdmFormDto dto = new MdmFormDto();
        dto.setFormCode("F1");
        when(mdmFormService.getCustomFormDetail(any(MdmForm.class))).thenReturn(dto);

        CommonFormInfoReq req = new CommonFormInfoReq();
        req.setFormCode("F1");
        R<CommonFormResp> result = commonFormRest.commonFormInfo(req);

        assertEquals("F1", result.getData().getFormCode());
    }

    @Test
    void commonFormRuleShouldReturnValidatorList() {
        MdmFormRuleFieldValidatorDto validator = new MdmFormRuleFieldValidatorDto();
        validator.setValidatorType("REQUIRED");
        when(mdmFormRuleFieldValidatorService.getFormRuleFieldValidatorList4Check("POST", "/save"))
                .thenReturn(List.of(validator));

        CommonFormRuleReq req = new CommonFormRuleReq();
        req.setApiMethod("POST");
        req.setApiUri("/save");
        R<List<CommonFormRuleResp>> result = commonFormRuleRest.commonFormRule(req);

        assertEquals(1, result.getData().size());
        assertEquals("REQUIRED", result.getData().get(0).getValidatorType());
    }

}
