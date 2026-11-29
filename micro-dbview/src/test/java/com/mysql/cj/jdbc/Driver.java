package com.mysql.cj.jdbc;

import java.sql.Connection;
import java.sql.DriverPropertyInfo;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.Properties;
import java.util.logging.Logger;

/**
 * 测试专用假 MySQL 驱动：类名与真实 com.mysql.cj.jdbc.Driver 一致，测试类路径优先于依赖 jar，从而被 Druid 加载。
 * 连接不涉及任何网络：jdbc:mockdb: 前缀返回测试预置的 mock Connection；jdbc:faildb: 前缀直接抛 SQLException 模拟连接失败。
 */
public class Driver implements java.sql.Driver {

    private static volatile Connection currentConnection;

    public static void provide(Connection connection) {
        Driver.currentConnection = connection;
    }

    public static void clear() {
        Driver.currentConnection = null;
    }

    @Override
    public Connection connect(String url, Properties info) throws SQLException {
        if (url != null && url.startsWith("jdbc:faildb:")) {
            throw new SQLException("mock connect failure: " + url);
        }
        if (url == null || !url.startsWith("jdbc:mockdb:")) {
            return null;
        }
        Connection connection = currentConnection;
        if (connection == null) {
            throw new SQLException("no mock connection provided for " + url);
        }
        return connection;
    }

    @Override
    public boolean acceptsURL(String url) {
        return url != null && (url.startsWith("jdbc:mockdb:") || url.startsWith("jdbc:faildb:"));
    }

    @Override
    public DriverPropertyInfo[] getPropertyInfo(String url, Properties info) {
        return new DriverPropertyInfo[0];
    }

    @Override
    public int getMajorVersion() {
        return 0;
    }

    @Override
    public int getMinorVersion() {
        return 0;
    }

    @Override
    public boolean jdbcCompliant() {
        return false;
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        throw new SQLFeatureNotSupportedException("not supported");
    }
}
