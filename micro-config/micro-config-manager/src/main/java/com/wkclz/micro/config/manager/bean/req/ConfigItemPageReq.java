package com.wkclz.micro.config.manager.bean.req;

import com.wkclz.web.bean.PageReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 配置项分页查询请求
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "配置项分页查询请求")
public class ConfigItemPageReq extends PageReq {

    @Schema(description = "配置键【模糊查询】")
    private String configKey;

}
