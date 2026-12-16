package com.wkclz.micro.shorturl.bean.resp;

import com.wkclz.web.bean.EntityResp;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 短链访问明细分页响应
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "短链访问明细分页响应")
public class SuVisitLogPageResp extends EntityResp {

    @Schema(description = "短码")
    private String shortCode;

    @Schema(description = "业务分类(冗余,便于聚合)")
    private String bizType;

    @Schema(description = "访客IP")
    private String ip;

    @Schema(description = "User-Agent")
    private String userAgent;

    @Schema(description = "来源页")
    private String referer;

}
