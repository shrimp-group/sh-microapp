package com.wkclz.micro.config.client.service;

import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.config.ConfigPropertySource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Description: 配置快照内存容器（key→快照），装配时 adopt 启动期注册的 ConfigPropertySource 活跃值视图保证同源；
 * manager 落库后直接调用 update/remove，PropertySource 实例不变、内容原地生效
 * @author wangkaicun
 */
@Slf4j
@Component
public class ConfigSnapshotHolder implements InitializingBean {

    private final ConcurrentHashMap<String, ConfigSnapshot> snapshots = new ConcurrentHashMap<>();

    /**
     * 活跃值视图：装配时 adopt 自启动期注册的 ConfigPropertySource，保证与 Environment 解析同源
     */
    private Map<String, String> values = new ConcurrentHashMap<>();

    /**
     * 启动期暂存：EnvironmentPostProcessor 加载的快照与属性源（context 装配时由 holder 取走后清空）
     */
    private static volatile List<ConfigSnapshot> pendingSnapshots;
    private static volatile ConfigPropertySource pendingPropertySource;

    /**
     * EnvironmentPostProcessor 加载完成后调用，暂存快照与属性源供 holder 装配时消费
     */
    public static void offerStartup(List<ConfigSnapshot> snapshots, ConfigPropertySource propertySource) {
        pendingSnapshots = snapshots;
        pendingPropertySource = propertySource;
    }

    /**
     * 取走并清空启动期暂存快照（未加载返回 null）
     */
    public static List<ConfigSnapshot> takeStartupSnapshots() {
        List<ConfigSnapshot> snapshots = pendingSnapshots;
        pendingSnapshots = null;
        return snapshots;
    }

    /**
     * 取走并清空启动期暂存属性源（未加载返回 null）
     */
    public static ConfigPropertySource takeStartupPropertySource() {
        ConfigPropertySource propertySource = pendingPropertySource;
        pendingPropertySource = null;
        return propertySource;
    }

    /**
     * 装配时消费启动期暂存：adopt 属性源活跃值视图并全量填充快照
     */
    @Override
    public void afterPropertiesSet() {
        ConfigPropertySource propertySource = takeStartupPropertySource();
        if (propertySource != null) {
            this.values = propertySource.valueView();
        }
        List<ConfigSnapshot> startup = takeStartupSnapshots();
        if (startup != null) {
            loadAll(startup);
        }
    }

    /**
     * 全量加载（清空重建），启动期使用
     */
    public void loadAll(List<ConfigSnapshot> list) {
        snapshots.clear();
        values.clear();
        list.forEach(snapshot -> {
            snapshots.put(snapshot.getKey(), snapshot);
            values.put(snapshot.getKey(), snapshot.getValue());
        });
        log.info("配置快照加载完成: {} 项", list.size());
    }

    /**
     * 按 key 更新快照（幂等），manager 落库后调用
     */
    public void update(String key, String value, ConfigType type) {
        snapshots.put(key, new ConfigSnapshot(key, value, type));
        values.put(key, value);
    }

    /**
     * 按 key 移除快照（幂等），manager 删除配置后调用；含默认值占位符的 @Value 刷新时自动回退 default
     */
    public void remove(String key) {
        snapshots.remove(key);
        values.remove(key);
    }

    /**
     * 读取快照，key 不存在返回 Optional.empty()
     */
    public Optional<ConfigSnapshot> get(String key) {
        return Optional.ofNullable(snapshots.get(key));
    }

    /**
     * 活跃值视图（与 ConfigPropertySource source 同一对象），供 PropertySource 共享
     */
    public Map<String, String> valueView() {
        return values;
    }

}
