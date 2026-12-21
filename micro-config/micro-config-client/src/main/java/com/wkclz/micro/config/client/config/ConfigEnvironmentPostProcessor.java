package com.wkclz.micro.config.client.config;

import com.wkclz.micro.config.client.bean.constant.ConfigConstants;
import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import com.wkclz.micro.config.client.service.ConfigSnapshotHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;

import java.util.List;

/**
 * Description: 启动期快照装配：经共用加载器 ConfigSnapshotLoader 原生 JDBC 加载 config_item 全量快照，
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
            List<ConfigSnapshot> snapshots = new ConfigSnapshotLoader().load(environment);
            ConfigPropertySource propertySource = ConfigPropertySource.of(snapshots);
            environment.getPropertySources().addFirst(propertySource);
            ConfigSnapshotHolder.offerStartup(snapshots, propertySource);
            log.info("{} 配置快照加载完成: {} 项", ConfigConstants.LOG_PREFIX, snapshots.size());
        } catch (Exception e) {
            log.warn("{} 配置快照加载失败，跳过注册（配置中心缺失不阻断宿主启动）", ConfigConstants.LOG_PREFIX, e);
        }
    }

}
