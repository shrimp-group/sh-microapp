package com.wkclz.micro.dag.bean.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "DAG 每日趋势项")
@Data
public class TrendItemResp {

    @Schema(description = "日期（yyyy-MM-dd）")
    private String date;

    @Schema(description = "当日发起数")
    private Long launched;

    @Schema(description = "当日成功数")
    private Long success;

    @Schema(description = "当日失败数")
    private Long failed;
}
