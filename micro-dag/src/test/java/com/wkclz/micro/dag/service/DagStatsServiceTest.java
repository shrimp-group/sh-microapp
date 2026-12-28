package com.wkclz.micro.dag.service;

import com.wkclz.micro.dag.bean.resp.DashboardResp;
import com.wkclz.micro.dag.bean.resp.RecentInstanceResp;
import com.wkclz.micro.dag.bean.resp.TrendItemResp;
import com.wkclz.micro.dag.mapper.DagInstanceMapper;
import com.wkclz.micro.dag.mapper.DagProcessMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DagStatsServiceTest {

    private DagInstanceMapper instanceMapper;
    private DagProcessMapper processMapper;
    private DagStatsService service;

    @BeforeEach
    void setUp() {
        instanceMapper = mock(DagInstanceMapper.class);
        processMapper = mock(DagProcessMapper.class);
        service = new DagStatsService();
        ReflectionTestUtils.setField(service, "instanceMapper", instanceMapper);
        ReflectionTestUtils.setField(service, "processMapper", processMapper);
    }

    @Test
    void dashboard_assemblesFourQueries() {
        DashboardResp overview = new DashboardResp();
        overview.setInstanceTotal(100L);
        when(instanceMapper.selectStatsOverview()).thenReturn(overview);
        when(processMapper.selectCountByEntity(any())).thenReturn(7L);
        when(instanceMapper.selectTrend()).thenReturn(List.of());
        when(instanceMapper.selectRecent()).thenReturn(List.of(new RecentInstanceResp()));

        DashboardResp resp = service.dashboard();

        // 4 条常数条 SQL：条件聚合 + 流程数 + 趋势 + 最近实例
        verify(instanceMapper).selectStatsOverview();
        verify(processMapper).selectCountByEntity(any());
        verify(instanceMapper).selectTrend();
        verify(instanceMapper).selectRecent();
        assertEquals(100L, resp.getInstanceTotal());
        assertEquals(7L, resp.getProcessCount());
        // 趋势固定 7 天（无数据日补 0）
        assertEquals(7, resp.getTrend().size());
        assertEquals(1, resp.getRecent().size());
    }

    @Test
    void dashboard_trendFillsMissingDays() {
        DashboardResp overview = new DashboardResp();
        when(instanceMapper.selectStatsOverview()).thenReturn(overview);
        when(processMapper.selectCountByEntity(any())).thenReturn(0L);
        // 仅今天有数据，其余 6 天无数据
        TrendItemResp today = new TrendItemResp();
        today.setDate(LocalDate.now().format(DateTimeFormatter.ISO_DATE));
        today.setLaunched(5L);
        today.setSuccess(3L);
        today.setFailed(2L);
        when(instanceMapper.selectTrend()).thenReturn(List.of(today));
        when(instanceMapper.selectRecent()).thenReturn(List.of());

        DashboardResp resp = service.dashboard();

        assertEquals(7, resp.getTrend().size());
        // 日期升序：首日为 6 天前（补 0），末日为今天（SQL 返回值原样透传）
        assertEquals(LocalDate.now().minusDays(6).format(DateTimeFormatter.ISO_DATE), resp.getTrend().get(0).getDate());
        assertEquals(0L, resp.getTrend().get(0).getLaunched());
        assertEquals(0L, resp.getTrend().get(0).getSuccess());
        assertEquals(0L, resp.getTrend().get(0).getFailed());
        assertEquals(LocalDate.now().format(DateTimeFormatter.ISO_DATE), resp.getTrend().get(6).getDate());
        assertEquals(5L, resp.getTrend().get(6).getLaunched());
        assertEquals(3L, resp.getTrend().get(6).getSuccess());
        assertEquals(2L, resp.getTrend().get(6).getFailed());
    }
}
