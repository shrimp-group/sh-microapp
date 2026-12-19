package com.wkclz.micro.ds.manager.bean.req;

import com.wkclz.micro.ds.client.bean.dto.DsParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * Description: 数据源新增请求
 * @author wangkaicun
 */
@Data
@Schema(description = "数据源新增请求")
public class DsSourceCreateReq implements Serializable {

    @Schema(description = "数据源编码（留空自动生成；字母开头，仅含字母/数字/下划线/中划线，长度 2~64）")
    private String dsCode;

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

    @Schema(description = "密码", requiredMode = Schema.RequiredMode.REQUIRED)
    private String password;

    @Schema(description = "连接参数")
    private List<DsParam> connectParams;

    @Schema(description = "只读标记 1-只读（默认） 0-读写")
    private Integer readonly;

    @Schema(description = "状态 1-启用（默认） 0-停用")
    private Integer status;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "备注")
    private String remark;

}
