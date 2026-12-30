package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.micro.form.bean.req.FormInfoInfoReq;
import com.wkclz.micro.form.bean.req.VersionCreateReq;
import com.wkclz.micro.form.bean.req.VersionPageReq;
import com.wkclz.micro.form.bean.resp.VersionResp;
import com.wkclz.micro.form.service.FormVersionService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 版本状态机：分页/详情/开新草稿/发布/删除。编辑已发布表单必须显式开新草稿
 */
@Tag(name = "2.版本管理", description = "版本状态机接口")
@Slf4j
@Validated
@RestController
@RequestMapping(Route.PREFIX)
public class FormVersionRest {

    @Resource
    private FormVersionService formVersionService;

    @Operation(summary = "6.版本-分页查询", description = "按表单编码分页查询版本列表，业务版本号倒序")
    @GetMapping(Route.VERSION_PAGE)
    public R<PageData<VersionResp>> versionPage(@Valid VersionPageReq req) {
        log.info("版本分页查询, req={}", req);
        FormVersion query = BeanUtil.cp(req, FormVersion.class);
        PageData<FormVersion> page = formVersionService.getVersionPage(query);
        PageData<VersionResp> newPage = PageData.convert(page, page.getRecords().stream().map(FormVersionRest::toResp).toList());
        return R.ok(newPage);
    }

    @Operation(summary = "7.版本-详情", description = "按ID查询版本详情，携带字段集（历史版本查看共用）")
    @GetMapping(Route.VERSION_INFO)
    public R<VersionResp> versionInfo(@Valid FormInfoInfoReq req) {
        log.info("版本详情查询, req={}", req);
        FormVersionService.VersionInfo info = formVersionService.getVersionInfo(req.getId());
        VersionResp resp = toResp(info.version());
        resp.setFields(info.fields());
        return R.ok(resp);
    }

    @Operation(summary = "8.版本-开新草稿", description = "创建 version=max+1 的 DRAFT 版本，同一表单同时仅一个草稿")
    @PostMapping(Route.VERSION_CREATE)
    public R<VersionResp> versionCreate(@RequestBody VersionCreateReq req) {
        log.info("版本开新草稿, req={}", req);
        FormVersion draft = formVersionService.createDraft(req.getFormCode());
        return R.ok(toResp(draft));
    }

    @Operation(summary = "9.版本-发布", description = "仅 DRAFT 可发布，旧 PUBLISHED 自动转 ARCHIVED，主表 current_version 更新")
    @PostMapping(Route.VERSION_PUBLISH)
    public R<VersionResp> versionPublish(@RequestParam("id") Long id) {
        log.info("版本发布, id={}", id);
        FormVersion version = formVersionService.publish(id);
        return R.ok(toResp(version));
    }

    @Operation(summary = "10.版本-删除", description = "仅 DRAFT 可删除，存在数据实例时拒绝")
    @PostMapping(Route.VERSION_REMOVE)
    public R<Integer> versionRemove(@RequestBody RemoveReq req) {
        log.info("版本删除, req={}", req);
        Integer removed = formVersionService.remove(req.getId());
        return R.ok(removed);
    }

    private static VersionResp toResp(FormVersion version) {
        VersionResp resp = BeanUtil.cp(version, VersionResp.class);
        resp.setVersion(version.getFormVersion());
        return resp;
    }

}
