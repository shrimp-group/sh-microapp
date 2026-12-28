package com.wkclz.micro.dag.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.dag.bean.resp.DashboardResp;
import com.wkclz.micro.dag.service.DagStatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "DAG-统计", description = "DAG 概览统计")
@Slf4j
@RestController
@RequestMapping(Route.PREFIX)
public class DagStatsRest {

    @Resource
    private DagStatsService service;

    @Operation(summary = "概览统计")
    @GetMapping(Route.STATS_DASHBOARD)
    public R<DashboardResp> dashboard() {
        return R.ok(service.dashboard());
    }
}
