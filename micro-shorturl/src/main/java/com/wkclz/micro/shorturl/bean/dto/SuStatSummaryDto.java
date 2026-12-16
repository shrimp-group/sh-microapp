package com.wkclz.micro.shorturl.bean.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * Description: 访问统计聚合 DTO（Mapper 统计查询结果映射）
 * @author wangkaicun
 */
@Data
@Schema(description = "访问统计聚合")
public class SuStatSummaryDto {

    @Schema(description = "短码")
    private String shortCode;

    @Schema(description = "业务分类")
    private String bizType;

    @Schema(description = "访问次数(PV)")
    private Long pv;

    @Schema(description = "独立访客数(UV)")
    private Long uv;

}
