package com.wkclz.micro.config.manager.bean.req;

import com.wkclz.web.bean.PageReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 变更历史分页查询请求（按 config_key 精确查询，前端按行查）
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "变更历史分页查询请求")
public class ConfigHistoryPageReq extends PageReq {

    @Schema(description = "配置键【精确查询】")
    private String configKey;

}
