package com.wkclz.micro.validate.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorCreateReq;
import com.wkclz.micro.validate.bean.resp.ValidateRuleValidatorResp;
import com.wkclz.micro.validate.service.ValidateRuleFieldValidatorService;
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
class ValidateRuleValidatorRestTest {

    @Mock
    private ValidateRuleFieldValidatorService validateRuleFieldValidatorService;

    @InjectMocks
    private ValidateRuleValidatorRest validateRuleValidatorRest;

    @Test
    void formRuleFieldAndValidatorShouldConvertList() {
        ValidateRuleFieldValidatorDto dto = new ValidateRuleFieldValidatorDto();
        dto.setValidatorType("REQUIRED");
        when(validateRuleFieldValidatorService.getValidateRuleFieldValidatorList("R1")).thenReturn(List.of(dto));

        R<List<ValidateRuleValidatorResp>> result = validateRuleValidatorRest.formRuleFieldAndValidator("R1");

        assertEquals(1, result.getData().size());
        assertEquals("REQUIRED", result.getData().get(0).getValidatorType());
    }

    @Test
    void formRuleFieldAndValidatorSaveShouldRejectEmptyList() {
        R<Integer> result = validateRuleValidatorRest.formRuleFieldAndValidatorSave(List.of());

        assertEquals("表单校验规则列表不能为空", result.getMsg());
    }

    @Test
    void formRuleFieldAndValidatorSaveShouldReturnCount() {
        when(validateRuleFieldValidatorService.saveBatch(anyList())).thenReturn(3);

        ValidateRuleValidatorCreateReq req = new ValidateRuleValidatorCreateReq();
        req.setFormRuleCode("R1");
        req.setFieldCode("$.name");
        req.setValidatorType("REQUIRED");

        R<Integer> result = validateRuleValidatorRest.formRuleFieldAndValidatorSave(List.of(req));

        assertEquals(3, result.getData());
    }

}
