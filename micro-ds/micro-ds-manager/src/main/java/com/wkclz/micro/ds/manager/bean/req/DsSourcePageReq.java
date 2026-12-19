package com.wkclz.micro.ds.manager.bean.req;

import com.wkclz.web.bean.PageReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 数据源分页查询请求
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "数据源分页查询请求")
public class DsSourcePageReq extends PageReq {

    @Schema(description = "关键字【编码/名称模糊查询】")
    private String keyword;

    @Schema(description = "状态 1-启用 0-停用")
    private Integer status;

    @Schema(description = "只读标记 1-只读 0-读写")
    private Integer readonly;

}
