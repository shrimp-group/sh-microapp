package com.wkclz.micro.config.manager.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.config.manager.bean.req.ConfigHistoryPageReq;
import com.wkclz.micro.config.manager.bean.resp.ConfigHistoryPageResp;
import com.wkclz.micro.config.manager.service.ConfigHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Description: 配置变更历史 REST（按 config_key 分页查询）
 * @author wangkaicun
 */
@Tag(name = "2.变更历史", description = "配置变更历史查询接口")
@Slf4j
@RestController
@RequestMapping(Route.PREFIX)
@Validated
public class ConfigHistoryRest {

    @Resource
    private ConfigHistoryService configHistoryService;

    @Operation(summary = "1.变更历史-分页查询", description = "按 config_key 精确分页查询变更历史，create_time 倒序")
    @GetMapping(Route.HISTORY_PAGE)
    public R<PageData<ConfigHistoryPageResp>> page(@Valid ConfigHistoryPageReq req) {
        log.info("变更历史分页查询, configKey={}", req.getConfigKey());
        return R.ok(configHistoryService.page(req));
    }

}
