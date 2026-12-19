package com.wkclz.micro.ds.client.bean.enums;

import com.wkclz.core.exception.ValidationException;

/**
 * Description: 数据库类型枚举（一期仅 MySQL）
 * @author wangkaicun
 */
public enum DsTypeEnum {

    MYSQL("jdbc:mysql://", "com.mysql.cj.jdbc.Driver");

    private final String urlPrefix;
    private final String driverClassName;

    DsTypeEnum(String urlPrefix, String driverClassName) {
        this.urlPrefix = urlPrefix;
        this.driverClassName = driverClassName;
    }

    /**
     * 按数据库类型名称匹配（忽略大小写），不支持的类型抛 ValidationException
     */
    public static DsTypeEnum of(String dbType) {
        for (DsTypeEnum type : values()) {
            if (type.name().equalsIgnoreCase(dbType)) {
                return type;
            }
        }
        throw ValidationException.of("不支持的数据库类型: {}", dbType);
    }

    public String getUrlPrefix() {
        return urlPrefix;
    }

    public String getDriverClassName() {
        return driverClassName;
    }

}
