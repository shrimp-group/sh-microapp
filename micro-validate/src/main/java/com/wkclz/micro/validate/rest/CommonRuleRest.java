package com.wkclz.micro.validate.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.bean.req.CommonRuleReq;
import com.wkclz.micro.validate.bean.resp.CommonRuleResp;
import com.wkclz.micro.validate.service.ValidateRuleFieldValidatorService;
import com.wkclz.tool.utils.BeanUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table mdm_form (表单) 示例rest 接口，代码重新生成会覆盖
 */
@Tag(name = "6.通用表单验证规则", description = "通用表单验证规则查询接口")
@Slf4j
@Validated
@RestController
@RequestMapping(Route.PREFIX)
public class CommonRuleRest {

    @Resource
    private ValidateRuleFieldValidatorService validateRuleFieldValidatorService;

    @Operation(summary = "1.通用表单验证规则-规则清单", description = "根据API方法和路径获取表单验证规则清单")
    @GetMapping(Route.COMMON_RULE)
    public R<List<CommonRuleResp>> commonFormRule(@Valid CommonRuleReq req) {
        log.info("表单验证规则清单查询, req={}", req);
        List<ValidateRuleFieldValidatorDto> validators = validateRuleFieldValidatorService.getValidateRuleFieldValidatorList4Check(req.getApiMethod(), req.getApiUri());
        List<CommonRuleResp> respList = BeanUtil.cp(validators, CommonRuleResp.class);
        return R.ok(respList);
    }

}
