package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.entity.Form;
import com.wkclz.micro.form.bean.req.FormCreateReq;
import com.wkclz.micro.form.bean.req.FormInfoReq;
import com.wkclz.micro.form.bean.req.FormPageReq;
import com.wkclz.micro.form.bean.req.FormUpdateReq;
import com.wkclz.micro.form.bean.resp.FormResp;
import com.wkclz.micro.form.cache.FormCache;
import com.wkclz.micro.form.service.FormService;
import com.wkclz.tool.utils.BeanUtil;
import com.wkclz.web.bean.RemoveReq;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 表单管理：CRUD + 启停
 */
@Tag(name = "1.表单管理", description = "表单管理接口")
@Slf4j
@Validated
@RestController
@RequestMapping(Route.PREFIX)
public class FormRest {

    @Resource
    private FormCache formCache;
    @Resource
    private FormService formService;

    @Operation(summary = "1.表单-分页查询", description = "根据条件分页查询表单列表")
    @GetMapping(Route.FORM_PAGE)
    public R<PageData<FormResp>> formPage(@Valid FormPageReq req) {
        log.info("表单分页查询, req={}", req);
        Form query = BeanUtil.cp(req, Form.class);
        PageData<Form> page = formService.getFormPage(query);
        PageData<FormResp> newPage = page.convert(FormResp.class);
        return R.ok(newPage);
    }

    @Operation(summary = "2.表单-详情", description = "根据ID查询表单详情")
    @GetMapping(Route.FORM_INFO)
    public R<FormResp> formInfo(@Valid FormInfoReq req) {
        log.info("表单详情查询, req={}", req);
        Form form = formService.getFormInfo(req.getId());
        return R.ok(BeanUtil.cp(form, FormResp.class));
    }

    @Operation(summary = "3.表单-创建", description = "新增表单，自动创建 v1 草稿版本")
    @PostMapping(Route.FORM_CREATE)
    public R<FormResp> formCreate(@RequestBody FormCreateReq req) {
        log.info("表单创建, req={}", req);
        Form form = BeanUtil.cp(req, Form.class);
        form = formService.create(form);
        return R.ok(BeanUtil.cp(form, FormResp.class));
    }

    @Operation(summary = "4.表单-修改", description = "修改表单（改名/启停，表单编码不可变更），变更后广播缓存刷新")
    @PostMapping(Route.FORM_UPDATE)
    public R<FormResp> formUpdate(@RequestBody FormUpdateReq req) {
        log.info("表单修改, req={}", req);
        Form param = BeanUtil.cp(req, Form.class);
        Form form = formService.update(param);
        formCache.clearCache();
        return R.ok(BeanUtil.cp(form, FormResp.class));
    }

    @Operation(summary = "5.表单-删除", description = "删除表单（存在数据实例时拒绝），级联删除字段集与全部版本")
    @PostMapping(Route.FORM_REMOVE)
    public R<Integer> formRemove(@RequestBody RemoveReq req) {
        log.info("表单删除, req={}", req);
        Integer removed = formService.remove(req.getId());
        formCache.clearCache();
        return R.ok(removed);
    }

}
