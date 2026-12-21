package com.wkclz.micro.config.manager.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.config.manager.bean.req.ConfigItemCreateReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemPageReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemRemoveReq;
import com.wkclz.micro.config.manager.bean.req.ConfigItemUpdateReq;
import com.wkclz.micro.config.manager.bean.resp.ConfigItemCreateResp;
import com.wkclz.micro.config.manager.bean.resp.ConfigItemPageResp;
import com.wkclz.micro.config.manager.service.ConfigItemService;
import com.wkclz.web.bean.IdReq;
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
 * Description: 配置项维护 REST（分页/详情/新增/修改/删除）
 * @author wangkaicun
 */
@Tag(name = "1.配置项管理", description = "配置项维护接口")
@Slf4j
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class ConfigItemRest {

    @Resource
    private ConfigItemService configItemService;

    @Operation(summary = "1.配置项-分页查询", description = "按 config_key 模糊分页查询，按 sort,id 排序")
    @GetMapping(Route.ITEM_PAGE)
    public R<PageData<ConfigItemPageResp>> page(@Valid ConfigItemPageReq req) {
        log.info("配置项分页查询, configKey={}", req.getConfigKey());
        return R.ok(configItemService.page(req));
    }

    @Operation(summary = "2.配置项-详情", description = "按 ID 查询配置项详情")
    @GetMapping(Route.ITEM_INFO)
    public R<ConfigItemPageResp> info(@Valid IdReq req) {
        log.info("配置项详情查询, id={}", req.getId());
        return R.ok(configItemService.info(req.getId()));
    }

    @Operation(summary = "3.配置项-新增", description = "键唯一、经非空/正则/函数校验链，写 CREATE 历史，提交后通知 client 刷新")
    @PostMapping(Route.ITEM_CREATE)
    public R<ConfigItemCreateResp> create(@Valid @RequestBody ConfigItemCreateReq req) {
        log.info("配置项新增, configKey={}", req.getConfigKey());
        return R.ok(configItemService.create(req));
    }

    @Operation(summary = "4.配置项-修改", description = "id+version 乐观锁，configKey 不可修改，写 UPDATE 历史，提交后通知 client 刷新")
    @PostMapping(Route.ITEM_UPDATE)
    public R<Void> update(@Valid @RequestBody ConfigItemUpdateReq req) {
        log.info("配置项修改, id={}, version={}", req.getId(), req.getVersion());
        configItemService.update(req);
        return R.ok();
    }

    @Operation(summary = "5.配置项-删除", description = "按 id 逻辑删除，写 DELETE 历史，提交后同步 client 快照")
    @PostMapping(Route.ITEM_REMOVE)
    public R<Void> remove(@Valid @RequestBody ConfigItemRemoveReq req) {
        log.info("配置项删除, id={}", req.getId());
        configItemService.remove(req);
        return R.ok();
    }

}
