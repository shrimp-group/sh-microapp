package com.wkclz.micro.ds.manager.bean.resp;

import com.wkclz.micro.ds.client.bean.dto.DsParam;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.tool.utils.BeanUtil;
import com.wkclz.web.bean.EntityResp;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * Description: 数据源详情响应（不返回密码）
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "数据源详情响应")
public class DsSourceResp extends EntityResp {

    @Schema(description = "数据源编码")
    private String dsCode;

    @Schema(description = "数据源名称")
    private String dsName;

    @Schema(description = "数据库类型")
    private String dbType;

    @Schema(description = "主机地址")
    private String host;

    @Schema(description = "端口")
    private Integer port;

    @Schema(description = "数据库名")
    private String databaseName;

    @Schema(description = "用户名")
    private String username;

    @Schema(description = "只读标记 1-只读 0-读写")
    private Integer readonly;

    @Schema(description = "状态 1-启用 0-停用")
    private Integer status;

    @Schema(description = "连接参数")
    private List<DsParam> connectParams;

    @Schema(description = "组装后的 JDBC URL")
    private String jdbcUrl;

    @Schema(description = "是否已设置密码")
    private Boolean hasPassword;

    public static DsSourceResp copy(DsSource source) {
        return BeanUtil.cp(source, DsSourceResp.class);
    }

}
