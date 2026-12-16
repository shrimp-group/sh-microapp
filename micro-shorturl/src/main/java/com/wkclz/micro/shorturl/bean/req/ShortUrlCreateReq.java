package com.wkclz.micro.shorturl.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Description: 短链创建请求
 * @author wangkaicun
 */
@Data
@Schema(description = "短链创建请求")
public class ShortUrlCreateReq implements Serializable {

    @NotBlank(message = "目标地址不能为空")
    @Schema(description = "目标地址", requiredMode = Schema.RequiredMode.REQUIRED)
    private String targetUrl;

    @Schema(description = "业务分类(自由字符串,仅统计维度)")
    private String bizType;

    @Schema(description = "过期时间")
    private LocalDateTime expireTime;

    @Schema(description = "自定义短码")
    private String customCode;

}
