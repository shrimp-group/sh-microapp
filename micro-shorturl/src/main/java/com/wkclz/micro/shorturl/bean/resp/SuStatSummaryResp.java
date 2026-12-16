package com.wkclz.micro.shorturl.bean.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * Description: 访问统计汇总响应
 * @author wangkaicun
 */
@Data
@Schema(description = "访问统计汇总响应")
public class SuStatSummaryResp implements Serializable {

    @Schema(description = "短码")
    private String shortCode;

    @Schema(description = "业务分类")
    private String bizType;

    @Schema(description = "访问次数(PV)")
    private Long pv;

    @Schema(description = "独立访客数(UV)")
    private Long uv;

}
