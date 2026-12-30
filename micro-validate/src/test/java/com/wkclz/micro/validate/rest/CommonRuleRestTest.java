package com.wkclz.micro.validate.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.bean.req.CommonRuleReq;
import com.wkclz.micro.validate.bean.resp.CommonRuleResp;
import com.wkclz.micro.validate.service.ValidateRuleFieldValidatorService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/**
 * 通用校验规则 REST 单元测试：按 apiMethod+apiUri 查询验证器清单
 */
@ExtendWith(MockitoExtension.class)
class CommonRuleRestTest {

    @Mock
    private ValidateRuleFieldValidatorService validateRuleFieldValidatorService;

    @InjectMocks
    private CommonRuleRest commonRuleRest;

    @Test
    void commonFormRuleShouldReturnValidatorList() {
        ValidateRuleFieldValidatorDto validator = new ValidateRuleFieldValidatorDto();
        validator.setValidatorType("REQUIRED");
        when(validateRuleFieldValidatorService.getValidateRuleFieldValidatorList4Check("POST", "/save"))
                .thenReturn(List.of(validator));

        CommonRuleReq req = new CommonRuleReq();
        req.setApiMethod("POST");
        req.setApiUri("/save");
        R<List<CommonRuleResp>> result = commonRuleRest.commonFormRule(req);

        assertEquals(1, result.getData().size());
        assertEquals("REQUIRED", result.getData().get(0).getValidatorType());
    }

}
