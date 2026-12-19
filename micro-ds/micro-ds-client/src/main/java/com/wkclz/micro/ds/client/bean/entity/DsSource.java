package com.wkclz.micro.ds.client.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table ds_source (数据源信息)
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DsSource extends BaseEntity {

    /**
     * 数据源编码，路由 key
     */
    @Schema(description = "数据源编码，路由 key")
    private String dsCode;

    /**
     * 数据源名称
     */
    @Schema(description = "数据源名称")
    private String dsName;

    /**
     * 数据库类型，一期仅 MYSQL
     */
    @Schema(description = "数据库类型，一期仅 MYSQL")
    private String dbType;

    /**
     * 主机地址
     */
    @Schema(description = "主机地址")
    private String host;

    /**
     * 端口
     */
    @Schema(description = "端口")
    private Integer port;

    /**
     * 数据库名
     */
    @Schema(description = "数据库名")
    private String databaseName;

    /**
     * 用户名
     */
    @Schema(description = "用户名")
    private String username;

    /**
     * 密码（配置 micro-ds.aes-key 时为 AES 密文，否则明文）
     */
    @Schema(description = "密码（配置 micro-ds.aes-key 时为 AES 密文，否则明文）")
    private String password;

    /**
     * 连接参数 JSON 数组：[{"key":"useSSL","value":"false"}]
     */
    @Schema(description = "连接参数 JSON 数组：[{\"key\":\"useSSL\",\"value\":\"false\"}]")
    private String connectParams;

    /**
     * 只读标记 1-只读 0-读写
     */
    @Schema(description = "只读标记 1-只读 0-读写")
    private Integer readonly;

    /**
     * 状态 1-启用 0-停用
     */
    @Schema(description = "状态 1-启用 0-停用")
    private Integer status;


    public static DsSource copy(DsSource source, DsSource target) {
        if (target == null) { target = new DsSource(); }
        if (source == null) { return target; }
        target.setId(source.getId());
        target.setDsCode(source.getDsCode());
        target.setDsName(source.getDsName());
        target.setDbType(source.getDbType());
        target.setHost(source.getHost());
        target.setPort(source.getPort());
        target.setDatabaseName(source.getDatabaseName());
        target.setUsername(source.getUsername());
        target.setPassword(source.getPassword());
        target.setConnectParams(source.getConnectParams());
        target.setReadonly(source.getReadonly());
        target.setStatus(source.getStatus());
        target.setSort(source.getSort());
        target.setCreateTime(source.getCreateTime());
        target.setCreateBy(source.getCreateBy());
        target.setUpdateTime(source.getUpdateTime());
        target.setUpdateBy(source.getUpdateBy());
        target.setRemark(source.getRemark());
        target.setVersion(source.getVersion());
        return target;
    }

    public static DsSource copyIfNotNull(DsSource source, DsSource target) {
        if (target == null) { target = new DsSource(); }
        if (source == null) { return target; }
        if (source.getId() != null) { target.setId(source.getId()); }
        if (source.getDsCode() != null) { target.setDsCode(source.getDsCode()); }
        if (source.getDsName() != null) { target.setDsName(source.getDsName()); }
        if (source.getDbType() != null) { target.setDbType(source.getDbType()); }
        if (source.getHost() != null) { target.setHost(source.getHost()); }
        if (source.getPort() != null) { target.setPort(source.getPort()); }
        if (source.getDatabaseName() != null) { target.setDatabaseName(source.getDatabaseName()); }
        if (source.getUsername() != null) { target.setUsername(source.getUsername()); }
        if (source.getPassword() != null) { target.setPassword(source.getPassword()); }
        if (source.getConnectParams() != null) { target.setConnectParams(source.getConnectParams()); }
        if (source.getReadonly() != null) { target.setReadonly(source.getReadonly()); }
        if (source.getStatus() != null) { target.setStatus(source.getStatus()); }
        if (source.getSort() != null) { target.setSort(source.getSort()); }
        if (source.getCreateTime() != null) { target.setCreateTime(source.getCreateTime()); }
        if (source.getCreateBy() != null) { target.setCreateBy(source.getCreateBy()); }
        if (source.getUpdateTime() != null) { target.setUpdateTime(source.getUpdateTime()); }
        if (source.getUpdateBy() != null) { target.setUpdateBy(source.getUpdateBy()); }
        if (source.getRemark() != null) { target.setRemark(source.getRemark()); }
        if (source.getVersion() != null) { target.setVersion(source.getVersion()); }
        return target;
    }

}
