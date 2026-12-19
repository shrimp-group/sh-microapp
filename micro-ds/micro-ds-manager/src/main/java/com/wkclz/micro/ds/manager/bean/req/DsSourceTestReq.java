package com.wkclz.micro.ds.manager.bean.req;

import com.wkclz.micro.ds.client.bean.dto.DsParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * Description: 数据源测试连接请求（表单内容可为未保存数据；仅传 id 时按已保存配置测试）
 * @author wangkaicun
 */
@Data
@Schema(description = "数据源测试连接请求")
public class DsSourceTestReq implements Serializable {

    @Schema(description = "主键ID（已保存数据源：密码留空时取已存密码）")
    private Long id;

    @Schema(description = "数据库类型，默认 MYSQL")
    private String dbType;

    @Schema(description = "主机地址")
    private String host;

    @Schema(description = "端口 1~65535")
    private Integer port;

    @Schema(description = "数据库名")
    private String databaseName;

    @Schema(description = "用户名")
    private String username;

    @Schema(description = "密码（留空且传 id 时取已存密码）")
    private String password;

    @Schema(description = "连接参数")
    private List<DsParam> connectParams;

    @Schema(description = "只读标记 1-只读 0-读写")
    private Integer readonly;

}
