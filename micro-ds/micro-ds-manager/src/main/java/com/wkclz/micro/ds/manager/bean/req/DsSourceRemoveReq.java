package com.wkclz.micro.ds.manager.bean.req;

import com.wkclz.web.bean.RemoveReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 数据源删除请求（id 或 ids）
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "数据源删除请求")
public class DsSourceRemoveReq extends RemoveReq {
}
