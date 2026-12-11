package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.flowable.client.bean.req.ProcessDefPageReq;
import com.wkclz.flowable.client.bean.req.ProcessDeployPageReq;
import com.wkclz.flowable.client.bean.resp.*;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.web.bean.RemoveReq;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 管理端透传查询：引擎侧流程定义/部署记录实时透传 sh-flowable-server，本地不缓存。
 * 命名对齐 SDK Resp 类 ProcessDef*（proc-def）；SDK 引擎术语（ProcessDefinitionClient/getDefinition）不改。
 */
@Slf4j
@Tag(name = "3.管理端-透传查询", description = "透传 flowable 流程定义/部署记录查询")
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class ProcessDefPassthroughRest {

    @Resource
    private FlowableClient flowableClient;

    @Operation(summary = "1.流程定义-分页查询")
    @GetMapping(Route.ADMIN_PROC_DEF_PAGE)
    public R<PageData<ProcessDefPageResp>> procDefPage(@Valid ProcessDefPageReq req) {
        return flowableClient.getDefinition().page(req);
    }

    @Operation(summary = "2.流程定义-详情")
    @GetMapping(Route.ADMIN_PROC_DEF_INFO)
    public R<ProcessDefResp> procDefInfo(@Parameter(description = "流程定义ID") @RequestParam String definitionId) {
        return flowableClient.getDefinition().info(definitionId);
    }

    @Operation(summary = "3.流程定义-列表")
    @GetMapping(Route.ADMIN_PROC_DEF_LIST)
    public R<List<ProcessDefListResp>> procDefList() {
        return flowableClient.getDefinition().list();
    }

    @Operation(summary = "4.部署记录-分页查询")
    @GetMapping(Route.ADMIN_DEPLOY_PAGE)
    public R<PageData<ProcessDeployPageResp>> deployPage(@Valid ProcessDeployPageReq req) {
        return flowableClient.getDeploy().page(req);
    }

    @Operation(summary = "5.部署记录-删除")
    @PostMapping(Route.ADMIN_DEPLOY_REMOVE)
    public R<Integer> deployRemove(@Valid @RequestBody RemoveReq req) {
        log.info("删除部署记录: id={}", req.getId());
        // 保持级联透传语义（cascade=false）
        return flowableClient.getDeploy().remove(req, false);
    }
}
