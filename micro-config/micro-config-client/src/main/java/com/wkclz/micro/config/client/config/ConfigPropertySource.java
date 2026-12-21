package com.wkclz.micro.config.client.config;

import com.wkclz.micro.config.client.bean.constant.ConfigConstants;
import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import org.springframework.core.env.MapPropertySource;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Description: 配置快照属性源（Environment 最高优先级）；source 为快照容器导出的活跃值视图，
 * 容器原地变更即时反映到 Environment 解析，PropertySource 实例保持不变
 * @author wangkaicun
 */
public class ConfigPropertySource extends MapPropertySource {

    public ConfigPropertySource(Map<String, Object> source) {
        super(ConfigConstants.PROPERTY_SOURCE_NAME, source);
    }

    /**
     * 快照转初始值视图构建属性源（PropertySource 在 holder 装配前即需可解析 @Value）
     */
    public static ConfigPropertySource of(List<ConfigSnapshot> snapshots) {
        Map<String, Object> values = new ConcurrentHashMap<>();
        snapshots.forEach(snapshot -> values.put(snapshot.getKey(), snapshot.getValue()));
        return new ConfigPropertySource(values);
    }

    /**
     * 活跃值视图（实际值均为 String，快照容器据此 adopt 保证与 Environment 解析同源）
     */
    @SuppressWarnings("unchecked")
    public Map<String, String> valueView() {
        return (Map<String, String>) (Map<?, ?>) getSource();
    }

}
