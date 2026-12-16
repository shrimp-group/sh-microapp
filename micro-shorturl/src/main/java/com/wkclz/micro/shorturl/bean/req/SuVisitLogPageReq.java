package com.wkclz.micro.shorturl.bean.req;

import com.wkclz.web.bean.PageReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * Description: 短链访问明细分页查询请求
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "短链访问明细分页查询请求")
public class SuVisitLogPageReq extends PageReq {

    @Schema(description = "短码【精确查询】")
    private String shortCode;

    @Schema(description = "业务分类【精确查询】")
    private String bizType;

    @Schema(description = "访问时间从(yyyy-MM-dd HH:mm:ss)")
    private LocalDateTime timeFrom;

    @Schema(description = "访问时间到(yyyy-MM-dd HH:mm:ss)")
    private LocalDateTime timeTo;

}
