package com.wkclz.micro.shorturl.bean.req;

import com.wkclz.web.bean.PageReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 短链分页查询请求
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "短链分页查询请求")
public class SuLinkPageReq extends PageReq {

    @Schema(description = "短码【精确查询】")
    private String shortCode;

    @Schema(description = "关键字【短码/目标地址模糊查询】")
    private String keyword;

    @Schema(description = "业务分类【精确查询】")
    private String bizType;

    @Schema(description = "状态 1-启用 0-停用")
    private Integer status;

    @Schema(description = "是否已过期")
    private Boolean expired;

}
