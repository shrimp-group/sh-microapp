package com.wkclz.micro.dag.service;

import com.wkclz.micro.dag.bean.entity.DagProcess;
import com.wkclz.micro.dag.bean.resp.DashboardResp;
import com.wkclz.micro.dag.bean.resp.TrendItemResp;
import com.wkclz.micro.dag.mapper.DagInstanceMapper;
import com.wkclz.micro.dag.mapper.DagProcessMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * DAG 概览统计：4 条常数条 SQL（条件聚合 / 流程数 / 日期趋势 / 最近实例），无循环内 DB 操作
 */
@Slf4j
@Service
public class DagStatsService {

    @Resource
    private DagProcessMapper processMapper;
    @Resource
    private DagInstanceMapper instanceMapper;

    /** 概览统计：overview 单条条件聚合 + processCount 空实体 count + trend 近 7 天（无数据日补 0）+ recent 最近 10 条 */
    public DashboardResp dashboard() {
        log.info("micro-dag: 概览统计");
        DashboardResp resp = instanceMapper.selectStatsOverview();
        resp.setProcessCount(processMapper.selectCountByEntity(new DagProcess()));
        resp.setTrend(fillTrendDays(instanceMapper.selectTrend()));
        resp.setRecent(instanceMapper.selectRecent());
        return resp;
    }

    /** 近 7 天（含今天）按日期升序补 0：SQL 返回行按日期入 Map，缺省日纯内存补 0 */
    private List<TrendItemResp> fillTrendDays(List<TrendItemResp> rows) {
        Map<String, TrendItemResp> rowMap = new HashMap<>();
        for (TrendItemResp row : rows) {
            rowMap.put(row.getDate(), row);
        }
        LocalDate today = LocalDate.now();
        List<TrendItemResp> trend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            String date = today.minusDays(i).format(DateTimeFormatter.ISO_DATE);
            TrendItemResp item = rowMap.get(date);
            if (item == null) {
                item = new TrendItemResp();
                item.setDate(date);
                item.setLaunched(0L);
                item.setSuccess(0L);
                item.setFailed(0L);
            }
            trend.add(item);
        }
        return trend;
    }
}
