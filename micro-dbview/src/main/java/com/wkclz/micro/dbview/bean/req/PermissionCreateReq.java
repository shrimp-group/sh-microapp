package com.wkclz.micro.dbview.bean.req;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PermissionCreateReq {
    @NotBlank(message = "数据源编码不能为空")
    private String dsCode;
    @NotBlank(message = "用户编码不能为空")
    private String userCode;
    @NotBlank(message = "权限等级不能为空")
    private String permissionLevel;
}
