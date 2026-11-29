package com.wkclz.micro.form.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.dto.MdmFormRuleFieldValidatorDto;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorCreateReq;
import com.wkclz.micro.form.bean.resp.MdmFormRuleValidatorResp;
import com.wkclz.micro.form.service.MdmFormRuleFieldValidatorService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

/**
 * 表单校验规则验证器 REST 单元测试：清单查询、批量保存（空列表拦截/正常保存）
 */
@ExtendWith(MockitoExtension.class)
class FormRuleValidatorRestTest {

    @Mock
    private MdmFormRuleFieldValidatorService mdmFormRuleFieldValidatorService;

    @InjectMocks
    private FormRuleValidatorRest formRuleValidatorRest;

    @Test
    void formRuleFieldAndValidatorShouldConvertList() {
        MdmFormRuleFieldValidatorDto dto = new MdmFormRuleFieldValidatorDto();
        dto.setValidatorType("REQUIRED");
        when(mdmFormRuleFieldValidatorService.getFormRuleFieldValidatorList("R1")).thenReturn(List.of(dto));

        R<List<MdmFormRuleValidatorResp>> result = formRuleValidatorRest.formRuleFieldAndValidator("R1");

        assertEquals(1, result.getData().size());
        assertEquals("REQUIRED", result.getData().get(0).getValidatorType());
    }

    @Test
    void formRuleFieldAndValidatorSaveShouldRejectEmptyList() {
        R<Integer> result = formRuleValidatorRest.formRuleFieldAndValidatorSave(List.of());

        assertEquals("表单校验规则列表不能为空", result.getMsg());
    }

    @Test
    void formRuleFieldAndValidatorSaveShouldReturnCount() {
        when(mdmFormRuleFieldValidatorService.saveBatch(anyList())).thenReturn(3);

        MdmFormRuleValidatorCreateReq req = new MdmFormRuleValidatorCreateReq();
        req.setFormRuleCode("R1");
        req.setFieldCode("$.name");
        req.setValidatorType("REQUIRED");

        R<Integer> result = formRuleValidatorRest.formRuleFieldAndValidatorSave(List.of(req));

        assertEquals(3, result.getData());
    }

}
