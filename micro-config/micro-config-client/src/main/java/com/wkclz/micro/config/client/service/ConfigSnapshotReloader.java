package com.wkclz.micro.config.client.service;

import com.wkclz.micro.config.client.bean.constant.ConfigConstants;
import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import com.wkclz.micro.config.client.config.ConfigSnapshotLoader;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Description: 配置快照重拉器：查库全量拉取 → 新旧快照 diff 出变更 keys → holder 全量替换；
 * ReentrantLock 串行化事件触发与轮询兜底的并发重拉；未 adopt 启动期属性源跳过刷新，
 * 查库失败保留旧快照不中断宿主
 * @author wangkaicun
 */
@Slf4j
@Component
public class ConfigSnapshotReloader {

    @Resource
    private ConfigSnapshotHolder holder;
    @Resource
    private ConfigSnapshotLoader loader;
    @Resource
    private Environment environment;

    private final ReentrantLock lock = new ReentrantLock();

    /**
     * 全量重拉快照并 diff 出变更 keys；无变更、未装载、查库失败均返回空集合
     */
    public Set<String> reload() {
        log.info("{} 配置快照刷新触发", ConfigConstants.LOG_PREFIX);
        if (!holder.isAdopted()) {
            log.warn("{} 配置快照未装载，跳过刷新", ConfigConstants.LOG_PREFIX);
            return Set.of();
        }
        lock.lock();
        try {
            List<ConfigSnapshot> newList = loader.load(environment);
            Map<String, String> oldValues = holder.valueView();
            Set<String> newKeys = new HashSet<>();
            Set<String> changed = new HashSet<>();
            for (ConfigSnapshot snapshot : newList) {
                newKeys.add(snapshot.getKey());
                if (!Objects.equals(oldValues.get(snapshot.getKey()), snapshot.getValue())) {
                    changed.add(snapshot.getKey());
                }
            }
            for (String oldKey : oldValues.keySet()) {
                if (!newKeys.contains(oldKey)) {
                    changed.add(oldKey);
                }
            }
            if (changed.isEmpty()) {
                return Set.of();
            }
            holder.loadAll(newList);
            log.info("{} 配置快照刷新完成: keys={}", ConfigConstants.LOG_PREFIX, changed);
            return changed;
        } catch (Exception e) {
            log.error("{} 配置快照刷新失败，保留旧快照", ConfigConstants.LOG_PREFIX, e);
            return Set.of();
        } finally {
            lock.unlock();
        }
    }

}
