package com.wkclz.micro.ds.manager.bean.req;

import com.wkclz.micro.ds.client.bean.dto.DsParam;
import com.wkclz.web.bean.UpdateReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * Description: 数据源修改请求（编码不可修改；密码留空表示不修改）
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "数据源修改请求")
public class DsSourceUpdateReq extends UpdateReq {

    @Schema(description = "数据源名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String dsName;

    @Schema(description = "数据库类型，默认 MYSQL")
    private String dbType;

    @Schema(description = "主机地址", requiredMode = Schema.RequiredMode.REQUIRED)
    private String host;

    @Schema(description = "端口 1~65535", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer port;

    @Schema(description = "数据库名", requiredMode = Schema.RequiredMode.REQUIRED)
    private String databaseName;

    @Schema(description = "用户名", requiredMode = Schema.RequiredMode.REQUIRED)
    private String username;

    @Schema(description = "密码（留空表示不修改）")
    private String password;

    @Schema(description = "连接参数")
    private List<DsParam> connectParams;

    @Schema(description = "只读标记 1-只读 0-读写")
    private Integer readonly;

    @Schema(description = "状态 1-启用 0-停用")
    private Integer status;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "备注")
    private String remark;

}
