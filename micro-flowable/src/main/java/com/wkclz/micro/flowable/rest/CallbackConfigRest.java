package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.flowable.bean.entity.FlowableCallbackConfig;
import com.wkclz.micro.flowable.bean.req.CallbackConfigCreateReq;
import com.wkclz.micro.flowable.bean.req.CallbackConfigPageReq;
import com.wkclz.micro.flowable.bean.req.CallbackConfigUpdateReq;
import com.wkclz.micro.flowable.bean.resp.CallbackConfigResp;
import com.wkclz.micro.flowable.service.FlowableCallbackConfigService;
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

@Slf4j
@Tag(name = "10.管理端-回调配置", description = "流程 HTTP 回调配置管理接口")
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class CallbackConfigRest {

    @Resource
    private FlowableCallbackConfigService callbackConfigService;

    @Operation(summary = "1.回调配置-分页查询", description = "processCode 必填，nodeKey/eventType/enabled 可选过滤；签名密钥 SQL 层掩码（有值固定 ******）")
    @GetMapping(Route.CALLBACK_PAGE)
    public R<PageData<CallbackConfigResp>> page(@Valid CallbackConfigPageReq req) {
        FlowableCallbackConfig query = BeanUtil.cp(req, FlowableCallbackConfig.class);
        PageData<FlowableCallbackConfig> page = callbackConfigService.getPage(query);
        return R.ok(page.convert(CallbackConfigResp.class));
    }

    @Operation(summary = "2.回调配置-新增", description = "eventType 缺省 ALL，enabled 缺省启用；节点级配置不支持订阅 PROCESS_END")
    @PostMapping(Route.CALLBACK_CREATE)
    public R<CallbackConfigResp> create(@Valid @RequestBody CallbackConfigCreateReq req) {
        return R.ok(BeanUtil.cp(callbackConfigService.create(req), CallbackConfigResp.class));
    }

    @Operation(summary = "3.回调配置-修改", description = "version 乐观锁；nodeKey 传空可清空（节点级改回流程级）；签名密钥 空=清空、含*=不变更（掩码回显）、明文=覆盖")
    @PostMapping(Route.CALLBACK_UPDATE)
    public R<CallbackConfigResp> update(@Valid @RequestBody CallbackConfigUpdateReq req) {
        return R.ok(BeanUtil.cp(callbackConfigService.update(req), CallbackConfigResp.class));
    }

    @Operation(summary = "4.回调配置-删除", description = "逻辑删除")
    @PostMapping(Route.CALLBACK_REMOVE)
    public R<Integer> remove(@Valid @RequestBody RemoveReq req) {
        return R.ok(callbackConfigService.remove(req.getId()));
    }
}
