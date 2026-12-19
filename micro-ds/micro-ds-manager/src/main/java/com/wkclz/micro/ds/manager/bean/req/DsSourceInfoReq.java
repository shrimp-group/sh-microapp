package com.wkclz.micro.ds.manager.bean.req;

import com.wkclz.web.bean.IdReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 数据源详情请求
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "数据源详情请求")
public class DsSourceInfoReq extends IdReq {
}
