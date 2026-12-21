package com.wkclz.micro.config.client.config;

import com.wkclz.micro.config.client.bean.constant.ConfigConstants;
import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Description: 配置快照共用加载器：读 spring.datasource 原生 JDBC 全量拉取 config_item（deleted=0），
 * 启动期 EnvironmentPostProcessor 与运行时重拉器共用，保证启动与运行时取数逻辑一致
 * @author wangkaicun
 */
@Slf4j
@Component
public class ConfigSnapshotLoader {

    /**
     * 全量读取 config_item 快照（deleted=0）；主库连接未配置抛 IllegalStateException，
     * JDBC/驱动异常向上传播由调用方容错
     */
    public List<ConfigSnapshot> load(Environment environment) throws SQLException {
        String url = environment.getProperty(ConfigConstants.DATASOURCE_URL);
        if (url == null || url.isBlank()) {
            throw new IllegalStateException("主库连接未配置（spring.datasource.url 缺失或为空）");
        }
        String driver = environment.getProperty(ConfigConstants.DATASOURCE_DRIVER);
        if (driver != null && !driver.isBlank()) {
            try {
                Class.forName(driver);
            } catch (ClassNotFoundException e) {
                throw new SQLException("JDBC 驱动类不存在: " + driver, e);
            }
        }
        log.info("{} 配置快照拉取: url={}", ConfigConstants.LOG_PREFIX, url);
        List<ConfigSnapshot> snapshots = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(url,
                 environment.getProperty(ConfigConstants.DATASOURCE_USERNAME),
                 environment.getProperty(ConfigConstants.DATASOURCE_PASSWORD));
             PreparedStatement statement = connection.prepareStatement(ConfigConstants.SNAPSHOT_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                snapshots.add(new ConfigSnapshot(resultSet.getString(1), resultSet.getString(2),
                    ConfigType.of(resultSet.getString(3))));
            }
        }
        return snapshots;
    }

}
