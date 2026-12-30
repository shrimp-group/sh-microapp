package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.dto.FormDataDto;
import com.wkclz.micro.form.bean.entity.FormData;
import com.wkclz.micro.form.bean.req.DataPageReq;
import com.wkclz.micro.form.bean.req.FormInfoInfoReq;
import com.wkclz.micro.form.bean.resp.DataInfoResp;
import com.wkclz.micro.form.service.FormDataService;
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
 * 数据实例管理：分页（formCode 必选）/详情（含字段元数据）/逻辑删除
 */
@Tag(name = "4.数据实例", description = "数据实例管理接口")
@Slf4j
@Validated
@RestController
@RequestMapping(Route.PREFIX)
public class FormDataRest {

    @Resource
    private FormDataService formDataService;

    @Operation(summary = "13.数据-分页查询", description = "formCode 必选 + version/提交人/时间范围可选，提交时间倒序")
    @GetMapping(Route.DATA_PAGE)
    public R<PageData<DataInfoResp>> dataPage(@Valid DataPageReq req) {
        log.info("数据实例分页查询, req={}", req);
        FormDataDto dto = new FormDataDto();
        dto.setFormCode(req.getFormCode());
        dto.setFormVersion(req.getVersion());
        dto.setCreateBy(req.getCreateBy());
        dto.setCreateTimeBegin(req.getCreateTimeBegin());
        dto.setCreateTimeEnd(req.getCreateTimeEnd());
        dto.setCurrent(req.getCurrent());
        dto.setSize(req.getSize());
        PageData<FormData> page = formDataService.getDataPage(dto);
        PageData<DataInfoResp> newPage = PageData.convert(page, page.getRecords().stream().map(FormDataRest::toResp).toList());
        return R.ok(newPage);
    }

    @Operation(summary = "14.数据-详情", description = "按ID查询数据详情，携带该版本字段元数据供前端按 label 渲染")
    @GetMapping(Route.DATA_INFO)
    public R<DataInfoResp> dataInfo(@Valid FormInfoInfoReq req) {
        log.info("数据实例详情查询, req={}", req);
        FormDataService.DataDetail detail = formDataService.getDataInfo(req.getId());
        DataInfoResp resp = toResp(detail.data());
        resp.setFields(detail.fields());
        return R.ok(resp);
    }

    @Operation(summary = "15.数据-逻辑删除", description = "按ID逻辑删除数据实例")
    @PostMapping(Route.DATA_REMOVE)
    public R<Integer> dataRemove(@RequestBody RemoveReq req) {
        log.info("数据实例删除, req={}", req);
        Integer removed = formDataService.removeData(req.getId());
        return R.ok(removed);
    }

    private static DataInfoResp toResp(FormData data) {
        DataInfoResp resp = BeanUtil.cp(data, DataInfoResp.class);
        resp.setVersion(data.getFormVersion());
        return resp;
    }
}
