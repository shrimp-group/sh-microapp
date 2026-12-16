package com.wkclz.micro.shorturl.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Description: 访问统计汇总请求（groupBy: code-按短码聚合 bizType-按业务分类聚合）
 * @author wangkaicun
 */
@Data
@Schema(description = "访问统计汇总请求")
public class SuStatSummaryReq implements Serializable {

    @Schema(description = "聚合维度 code-按短码 bizType-按业务分类")
    private String groupBy;

    @Schema(description = "短码【精确查询】")
    private String shortCode;

    @Schema(description = "业务分类【精确查询】")
    private String bizType;

    @Schema(description = "访问时间从(yyyy-MM-dd HH:mm:ss)")
    private LocalDateTime timeFrom;

    @Schema(description = "访问时间到(yyyy-MM-dd HH:mm:ss)")
    private LocalDateTime timeTo;

}
