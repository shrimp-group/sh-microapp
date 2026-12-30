package com.wkclz.micro.validate.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.validate.cache.ValidateRuleCache;
import com.wkclz.micro.validate.bean.dto.ValidateRuleDto;
import com.wkclz.micro.validate.bean.entity.ValidateRule;
import com.wkclz.micro.validate.bean.req.ValidateRuleCreateReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleInfoReq;
import com.wkclz.micro.validate.bean.req.ValidateRulePageReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleUpdateReq;
import com.wkclz.micro.validate.bean.resp.ValidateRuleResp;
import com.wkclz.micro.validate.service.ValidateRuleService;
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
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table validate_rule (表单校验规则) 示例rest 接口，代码重新生成会覆盖
 */
@Tag(name = "2.表单校验规则", description = "表单校验规则管理接口")
@Slf4j
@Validated
@RestController
@RequestMapping(Route.PREFIX)
public class ValidateRuleRest {

    @Resource
    private ValidateRuleCache validateRuleCache;
    @Resource
    private ValidateRuleService validateRuleService;

    @Operation(summary = "1.表单校验规则-分页查询", description = "根据条件分页查询表单校验规则列表")
    @GetMapping(Route.RULE_PAGE)
    public R<PageData<ValidateRuleResp>> validateRulePage(@Valid ValidateRulePageReq req) {
        log.info("表单校验规则分页查询, req={}", req);
        ValidateRuleDto dto = BeanUtil.cp(req, ValidateRuleDto.class);
        PageData<ValidateRuleDto> page = validateRuleService.customPage(dto);
        PageData<ValidateRuleResp> newPage = page.convert(ValidateRuleResp.class);
        return R.ok(newPage);
    }

    @Operation(summary = "2.表单校验规则-详情", description = "根据ID查询表单校验规则详情")
    @GetMapping(Route.RULE_INFO)
    public R<ValidateRuleResp> validateRuleInfo(@Valid ValidateRuleInfoReq req) {
        log.info("表单校验规则详情查询, req={}", req);
        ValidateRule entity = validateRuleService.selectById(req.getId());
        if (entity == null) {
            return R.error("id is error");
        }
        ValidateRuleResp resp = BeanUtil.cp(entity, ValidateRuleResp.class);
        return R.ok(resp);
    }

    @Operation(summary = "3.表单校验规则-创建", description = "新增表单校验规则")
    @PostMapping(Route.RULE_CREATE)
    public R<ValidateRuleResp> validateRuleCreate(@RequestBody ValidateRuleCreateReq req) {
        log.info("表单校验规则创建, req={}", req);
        ValidateRule entity = BeanUtil.cp(req, ValidateRule.class);
        entity = validateRuleService.create(entity);
        validateRuleCache.clearCache();
        ValidateRuleResp resp = BeanUtil.cp(entity, ValidateRuleResp.class);
        return R.ok(resp);
    }

    @Operation(summary = "4.表单校验规则-修改", description = "修改表单校验规则")
    @PostMapping(Route.RULE_UPDATE)
    public R<ValidateRuleResp> validateRuleUpdate(@RequestBody ValidateRuleUpdateReq req) {
        log.info("表单校验规则修改, req={}", req);
        ValidateRule entity = BeanUtil.cp(req, ValidateRule.class);
        entity = validateRuleService.update(entity);
        validateRuleCache.clearCache();
        ValidateRuleResp resp = BeanUtil.cp(entity, ValidateRuleResp.class);
        return R.ok(resp);
    }

    @Operation(summary = "5.表单校验规则-删除", description = "删除表单校验规则")
    @PostMapping(Route.RULE_REMOVE)
    public R<Integer> validateRuleRemove(@RequestBody RemoveReq req) {
        log.info("表单校验规则删除, req={}", req);
        ValidateRule entity = new ValidateRule();
        entity.setId(req.getId());
        Integer i = validateRuleService.customRemove(entity);
        validateRuleCache.clearCache();
        return R.ok(i);
    }

}
