package com.wkclz.micro.dag.bean.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "DAG 概览统计响应")
@Data
public class DashboardResp {

    @Schema(description = "流程总数")
    private Long processCount;

    @Schema(description = "历史执行实例总数")
    private Long instanceTotal;

    @Schema(description = "今日发起数（create_time 落自然日）")
    private Long todayLaunched;

    @Schema(description = "今日成功数（status=SUCCESS 且 create_time 落自然日）")
    private Long todaySuccess;

    @Schema(description = "今日失败数（status=FAILED 且 create_time 落自然日）")
    private Long todayFailed;

    @Schema(description = "运行中实例数（status=RUNNING 全量，不限日期）")
    private Long runningCount;

    @Schema(description = "近 7 天趋势（含今天，按日期升序，无数据日补 0）")
    private List<TrendItemResp> trend;

    @Schema(description = "最近 10 条执行实例")
    private List<RecentInstanceResp> recent;
}
