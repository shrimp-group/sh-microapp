package com.wkclz.micro.shorturl.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * Description: 短链状态变更请求
 * @author wangkaicun
 */
@Data
@Schema(description = "短链状态变更请求")
public class SuLinkStatusReq implements Serializable {

    @NotNull(message = "主键ID不能为空")
    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;

    @NotNull(message = "状态不能为空")
    @Schema(description = "状态 1-启用 0-停用", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer status;

}
