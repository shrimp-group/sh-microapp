package com.wkclz.micro.dbview.bean.req;

import com.wkclz.web.bean.UpdateReq;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class PermissionUpdateReq extends UpdateReq {
    @NotBlank(message = "数据源编码不能为空")
    private String dsCode;
    @NotBlank(message = "用户编码不能为空")
    private String userCode;
    @NotBlank(message = "权限等级不能为空")
    private String permissionLevel;
}
