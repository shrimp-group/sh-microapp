package com.wkclz.micro.config.client.config;

import com.wkclz.micro.config.client.bean.constant.ConfigConstants;
import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.service.ConfigSnapshotHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Description: 启动期快照装配：读 spring.datasource 原生 JDBC 加载 config_item 全量快照，
 * 注册 Environment 最高优先级 PropertySource 并暂存快照供 holder 消费；
 * url 缺失或 JDBC 异常均以 log.warn 跳过（配置中心缺失不阻断宿主启动）
 * @author wangkaicun
 */
@Slf4j
public class ConfigEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String url = environment.getProperty(ConfigConstants.DATASOURCE_URL);
        if (url == null || url.isBlank()) {
            log.warn("{} 主库未配置，跳过配置快照加载（配置中心缺失不阻断宿主启动）", ConfigConstants.LOG_PREFIX);
            return;
        }
        try {
            String driver = environment.getProperty(ConfigConstants.DATASOURCE_DRIVER);
            if (driver != null && !driver.isBlank()) {
                Class.forName(driver);
            }
            List<ConfigSnapshot> snapshots = load(url,
                environment.getProperty(ConfigConstants.DATASOURCE_USERNAME),
                environment.getProperty(ConfigConstants.DATASOURCE_PASSWORD));
            ConfigPropertySource propertySource = new ConfigPropertySource(toValueMap(snapshots));
            environment.getPropertySources().addFirst(propertySource);
            ConfigSnapshotHolder.offerStartup(snapshots, propertySource);
            log.info("{} 配置快照加载完成: {} 项", ConfigConstants.LOG_PREFIX, snapshots.size());
        } catch (Exception e) {
            log.warn("{} 配置快照加载失败，跳过注册（配置中心缺失不阻断宿主启动）", ConfigConstants.LOG_PREFIX, e);
        }
    }

    /**
     * 全量读取 config_item 快照（deleted=0）
     */
    private List<ConfigSnapshot> load(String url, String username, String password) throws SQLException {
        List<ConfigSnapshot> snapshots = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement statement = connection.prepareStatement(ConfigConstants.SNAPSHOT_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                snapshots.add(new ConfigSnapshot(resultSet.getString(1), resultSet.getString(2),
                    ConfigType.of(resultSet.getString(3))));
            }
        }
        return snapshots;
    }

    /**
     * 快照转初始值视图（PropertySource 在 holder 装配前即需可解析 @Value）
     */
    private Map<String, Object> toValueMap(List<ConfigSnapshot> snapshots) {
        Map<String, Object> values = new ConcurrentHashMap<>();
        snapshots.forEach(snapshot -> values.put(snapshot.getKey(), snapshot.getValue()));
        return values;
    }

}
