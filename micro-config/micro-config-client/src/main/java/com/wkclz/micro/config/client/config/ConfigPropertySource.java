package com.wkclz.micro.config.client.config;

import com.wkclz.micro.config.client.bean.constant.ConfigConstants;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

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
     * 活跃值视图（实际值均为 String，快照容器据此 adopt 保证与 Environment 解析同源）
     */
    @SuppressWarnings("unchecked")
    public Map<String, String> valueView() {
        return (Map<String, String>) (Map<?, ?>) getSource();
    }

}
