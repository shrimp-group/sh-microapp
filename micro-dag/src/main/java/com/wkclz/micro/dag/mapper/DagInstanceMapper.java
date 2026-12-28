package com.wkclz.micro.dag.mapper;

import com.wkclz.micro.dag.bean.entity.DagInstance;
import com.wkclz.micro.dag.bean.req.InstancePageReq;
import com.wkclz.micro.dag.bean.resp.DashboardResp;
import com.wkclz.micro.dag.bean.resp.RecentInstanceResp;
import com.wkclz.micro.dag.bean.resp.TrendItemResp;
import com.wkclz.mybatis.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface DagInstanceMapper extends BaseMapper<DagInstance> {

    /** 查询运行中的实例 id（调度扫描范围） */
    List<DagInstance> listRunning();

    /** 概览统计单条条件聚合：历史总数/今日发起/今日成功/今日失败/运行中 */
    DashboardResp selectStatsOverview();

    /** 近 7 天每日趋势（发起/成功/失败），GROUP BY 日期升序，无数据日由服务层补 0 */
    List<TrendItemResp> selectTrend();

    /** 最近 10 条执行实例（JOIN dag_process 回填流程名称），按 id 倒序 */
    List<RecentInstanceResp> selectRecent();

    /** 条件分页统计（等值过滤 + 创建时间范围） */
    long selectCountByCondition(InstancePageReq req);

    /** 条件分页查询（等值过滤 + 创建时间范围，LIMIT 分页） */
    List<DagInstance> selectByConditionWithLimit(InstancePageReq req);
}
