package com.wkclz.micro.shorturl.bean.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Description: 短链创建响应
 * @author wangkaicun
 */
@Data
@Schema(description = "短链创建响应")
public class ShortUrlCreateResp implements Serializable {

    @Schema(description = "完整短链地址")
    private String shortUrl;

    @Schema(description = "短码")
    private String shortCode;

    @Schema(description = "过期时间")
    private LocalDateTime expireTime;

}
