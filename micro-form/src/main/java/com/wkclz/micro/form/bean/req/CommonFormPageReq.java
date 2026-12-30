package com.wkclz.micro.form.bean.req;

import com.wkclz.web.bean.PageReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "客户端启用中表单分页请求")
public class CommonFormPageReq extends PageReq {

    @Schema(description = "表单名称【支持模糊查询】")
    private String formName;
}
