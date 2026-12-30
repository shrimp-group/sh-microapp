package com.wkclz.micro.validate.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorCreateReq;
import com.wkclz.micro.validate.bean.resp.ValidateRuleValidatorResp;
import com.wkclz.micro.validate.service.ValidateRuleFieldValidatorService;
import com.wkclz.tool.utils.BeanUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table validate_rule (表单校验规则) 示例rest 接口，代码重新生成会覆盖
 */
@Tag(name = "3.表单校验规则验证器", description = "表单校验规则验证器管理接口")
@Slf4j
@Validated
@RestController
@RequestMapping(Route.PREFIX)
public class ValidateRuleValidatorRest {

    @Resource
    private ValidateRuleFieldValidatorService validateRuleFieldValidatorService;

    @Operation(summary = "6.表单校验规则-字段及验证器", description = "根据规则编码获取字段及验证器列表")
    @GetMapping(Route.RULE_FIELD_AND_VALIDATOR)
    public R<List<ValidateRuleValidatorResp>> formRuleFieldAndValidator(@RequestParam String formRuleCode) {
        log.info("字段及验证器列表查询, formRuleCode={}", formRuleCode);
        List<ValidateRuleFieldValidatorDto> validatorList = validateRuleFieldValidatorService.getValidateRuleFieldValidatorList(formRuleCode);
        List<ValidateRuleValidatorResp> respList = BeanUtil.cp(validatorList, ValidateRuleValidatorResp.class);
        return R.ok(respList);
    }

    @Operation(summary = "7.表单校验规则-字段及验证器保存", description = "批量保存字段及验证器")
    @PostMapping(Route.RULE_FIELD_AND_VALIDATOR_SAVE)
    public R<Integer> formRuleFieldAndValidatorSave(@RequestBody List<ValidateRuleValidatorCreateReq> reqList) {
        log.info("字段及验证器批量保存, size={}", reqList.size());
        if (CollectionUtils.isEmpty(reqList)) {
            return R.error("表单校验规则列表不能为空");
        }
        List<ValidateRuleFieldValidatorDto> validators = BeanUtil.cp(reqList, ValidateRuleFieldValidatorDto.class);
        Integer save = validateRuleFieldValidatorService.saveBatch(validators);
        return R.ok(save);
    }

}
