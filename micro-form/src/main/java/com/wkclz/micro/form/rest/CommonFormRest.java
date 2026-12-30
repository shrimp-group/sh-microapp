package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.dto.FormCacheDto;
import com.wkclz.micro.form.bean.entity.FormInfo;
import com.wkclz.micro.form.bean.req.CommonFormDetailReq;
import com.wkclz.micro.form.bean.req.CommonFormPageReq;
import com.wkclz.micro.form.bean.req.DataSubmitReq;
import com.wkclz.micro.form.bean.resp.CommonFormDetailResp;
import com.wkclz.micro.form.bean.resp.FormInfoResp;
import com.wkclz.micro.form.cache.FormCache;
import com.wkclz.micro.form.service.FormDataService;
import com.wkclz.micro.form.service.FormInfoService;
import com.wkclz.tool.utils.BeanUtil;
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
 * 客户端接入：启用中表单分页、渲染定义查询、数据提交
 */
@Tag(name = "5.通用表单", description = "客户端表单接入接口")
@Slf4j
@Validated
@RestController
@RequestMapping(Route.PREFIX)
public class CommonFormRest {

    @Resource
    private FormCache formCache;
    @Resource
    private FormInfoService formInfoService;
    @Resource
    private FormDataService formDataService;

    @Operation(summary = "16.通用表单-分页", description = "启用中表单分页查询，供客户端表单选择")
    @GetMapping(Route.COMMON_FORM_PAGE)
    public R<PageData<FormInfoResp>> commonFormPage(@Valid CommonFormPageReq req) {
        log.info("通用表单分页查询, req={}", req);
        FormInfo query = BeanUtil.cp(req, FormInfo.class);
        PageData<FormInfo> page = formInfoService.getEnabledFormPage(query);
        PageData<FormInfoResp> newPage = page.convert(FormInfoResp.class);
        return R.ok(newPage);
    }

    @Operation(summary = "17.通用表单-渲染定义", description = "按表单编码返回当前 PUBLISHED 版本与字段集（停用/未发布返回业务错误）")
    @GetMapping(Route.COMMON_FORM_DETAIL)
    public R<CommonFormDetailResp> commonFormDetail(@Valid CommonFormDetailReq req) {
        log.info("通用表单渲染定义查询, req={}", req);
        FormInfo form = formInfoService.getEnabledForm(req.getFormCode());
        FormCacheDto cached = formCache.getPublishedForm(req.getFormCode());
        if (cached == null) {
            throw ValidationException.of("表单暂无已发布版本: " + req.getFormCode());
        }
        CommonFormDetailResp resp = new CommonFormDetailResp();
        resp.setFormCode(form.getFormCode());
        resp.setFormName(form.getFormName());
        resp.setVersion(cached.getVersion());
        resp.setFields(cached.getFields());
        return R.ok(resp);
    }

    @Operation(summary = "18.通用表单-数据提交", description = "按 PUBLISHED 版本字段集服务端权威校验（fail-fast），入库并绑定版本")
    @PostMapping(Route.COMMON_FORM_DATA_SUBMIT)
    public R<Long> commonFormDataSubmit(@RequestBody DataSubmitReq req) {
        log.info("通用表单数据提交, req={}", req);
        Long id = formDataService.submit(req.getFormCode(), req.getData());
        return R.ok(id);
    }
}
