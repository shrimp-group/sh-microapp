package com.wkclz.micro.config.manager.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * Description: 配置项删除请求（单条）
 * @author wangkaicun
 */
@Data
@Schema(description = "配置项删除请求")
public class ConfigItemRemoveReq implements Serializable {

    @NotNull(message = "主键ID不能为空")
    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;

}
