package com.wkclz.micro.shorturl.bean.resp;

import com.wkclz.web.bean.EntityResp;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * Description: 短链详情响应
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "短链详情响应")
public class SuLinkResp extends EntityResp {

    @Schema(description = "短码")
    private String shortCode;

    @Schema(description = "目标地址")
    private String targetUrl;

    @Schema(description = "业务分类(自由字符串,仅统计维度)")
    private String bizType;

    @Schema(description = "过期时间")
    private LocalDateTime expireTime;

    @Schema(description = "状态 1-启用 0-停用")
    private Integer status;

    @Schema(description = "累计访问次数(PV)")
    private Long visitCount;

    @Schema(description = "是否自定义短码 1-是 0-否")
    private Integer customFlag;

    @Schema(description = "完整短链地址")
    private String shortUrl;

}
