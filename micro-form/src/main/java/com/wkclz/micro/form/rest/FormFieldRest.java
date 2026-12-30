package com.wkclz.micro.form.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.req.FieldListReq;
import com.wkclz.micro.form.bean.req.FieldSaveReq;
import com.wkclz.micro.form.service.FormFieldService;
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

import java.util.List;

/**
 * 字段设计：按版本查询与整版替换保存（仅 DRAFT 可写）
 */
@Tag(name = "3.字段设计", description = "字段集管理接口")
@Slf4j
@Validated
@RestController
@RequestMapping(Route.PREFIX)
public class FormFieldRest {

    @Resource
    private FormFieldService formFieldService;

    @Operation(summary = "11.字段-按版本查询", description = "按 formCode + version 返回字段数组（设计器回显/历史版本查看共用）")
    @GetMapping(Route.FIELD_LIST)
    public R<List<FormField>> fieldList(@Valid FieldListReq req) {
        log.info("字段集查询, req={}", req);
        List<FormField> fields = formFieldService.getFields(req.getFormCode(), req.getVersion());
        return R.ok(fields);
    }

    @Operation(summary = "12.字段-整版保存", description = "仅 DRAFT 可写，事务内按提交数组全量替换该版本字段（含 sort）")
    @PostMapping(Route.FIELD_SAVE)
    public R<Integer> fieldSave(@Valid @RequestBody FieldSaveReq req) {
        log.info("字段集保存, req={}", req);
        List<FormField> fields = formFieldService.saveFields(req.getFormCode(), req.getVersion(), req.getFields());
        return R.ok(fields.size());
    }
}
