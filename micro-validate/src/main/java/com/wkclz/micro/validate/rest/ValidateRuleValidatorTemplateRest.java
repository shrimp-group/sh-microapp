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
import com.wkclz.tool.utils.BeanUtil;
import com.wkclz.web.bean.RemoveReq;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * Description Create by sh-generator
 * @author shrimp
 * @table validate_validator_template (表单校验规则-模板) 示例rest 接口，代码重新生成会覆盖
 */
@Tag(name = "4.表单校验规则模板", description = "表单校验规则模板管理接口")
@Slf4j
@Validated
@RestController
@RequestMapping(Route.PREFIX)
public class ValidateRuleValidatorTemplateRest {

    @Resource
    private ValidateRuleValidatorTemplateService validateRuleValidatorTemplateService;

    @Operation(summary = "1.表单校验规则模板-分页查询", description = "根据条件分页查询表单校验规则模板列表")
    @GetMapping(Route.RULE_VALIDATOR_TEMPLATE_PAGE)
    public R<PageData<ValidateRuleValidatorTemplateResp>> validateRuleValidatorTemplatePage(@Valid ValidateRuleValidatorTemplatePageReq req) {
        log.info("表单校验规则模板分页查询, req={}", req);
        ValidateRuleValidatorTemplate entity = BeanUtil.cp(req, ValidateRuleValidatorTemplate.class);
        PageData<ValidateRuleValidatorTemplate> page = validateRuleValidatorTemplateService.getValidatorTemplatePage(entity);
        PageData<ValidateRuleValidatorTemplateResp> newPage = page.convert(ValidateRuleValidatorTemplateResp.class);
        return R.ok(newPage);
    }

    @Operation(summary = "2.表单校验规则模板-详情", description = "根据ID查询表单校验规则模板详情")
    @GetMapping(Route.RULE_VALIDATOR_TEMPLATE_INFO)
    public R<ValidateRuleValidatorTemplateResp> validateRuleValidatorTemplateInfo(ValidateRuleValidatorTemplateInfoReq req) {
        log.info("表单校验规则模板详情查询, req={}", req);
        ValidateRuleValidatorTemplate entity = validateRuleValidatorTemplateService.selectById(req.getId());
        if (entity == null) {
            return R.error("id is error");
        }
        ValidateRuleValidatorTemplateResp resp = BeanUtil.cp(entity, ValidateRuleValidatorTemplateResp.class);
        return R.ok(resp);
    }

    @Operation(summary = "3.表单校验规则模板-创建", description = "新增表单校验规则模板")
    @PostMapping(Route.RULE_VALIDATOR_TEMPLATE_CREATE)
    public R<ValidateRuleValidatorTemplateResp> validateRuleValidatorTemplateCreate(@RequestBody ValidateRuleValidatorTemplateCreateReq req) {
        log.info("表单校验规则模板创建, req={}", req);
        ValidateRuleValidatorTemplate entity = BeanUtil.cp(req, ValidateRuleValidatorTemplate.class);
        entity = validateRuleValidatorTemplateService.create(entity);
        ValidateRuleValidatorTemplateResp resp = BeanUtil.cp(entity, ValidateRuleValidatorTemplateResp.class);
        return R.ok(resp);
    }

    @Operation(summary = "4.表单校验规则模板-修改", description = "修改表单校验规则模板")
    @PostMapping(Route.RULE_VALIDATOR_TEMPLATE_UPDATE)
    public R<ValidateRuleValidatorTemplateResp> validateRuleValidatorTemplateUpdate(@RequestBody ValidateRuleValidatorTemplateUpdateReq req) {
        log.info("表单校验规则模板修改, req={}", req);
        ValidateRuleValidatorTemplate entity = BeanUtil.cp(req, ValidateRuleValidatorTemplate.class);
        entity = validateRuleValidatorTemplateService.update(entity);
        ValidateRuleValidatorTemplateResp resp = BeanUtil.cp(entity, ValidateRuleValidatorTemplateResp.class);
        return R.ok(resp);
    }

    @Operation(summary = "5.表单校验规则模板-删除", description = "删除表单校验规则模板")
    @PostMapping(Route.RULE_VALIDATOR_TEMPLATE_REMOVE)
    public R<Integer> validateRuleValidatorTemplateRemove(@RequestBody RemoveReq req) {
        log.info("表单校验规则模板删除, req={}", req);
        validateRuleValidatorTemplateService.deleteById(req.getId());
        return R.ok(1);
    }

}
