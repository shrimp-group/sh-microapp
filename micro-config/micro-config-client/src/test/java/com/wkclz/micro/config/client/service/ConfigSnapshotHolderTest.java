package com.wkclz.micro.config.client.service;

import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.config.ConfigPropertySource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 快照容器：adopt 启动期属性源值视图（identity）与 isAdopted 标记、启动快照消费（含无属性源场景）、全量加载替换
 */
class ConfigSnapshotHolderTest {

    @AfterEach
    void cleanup() {
        ConfigSnapshotHolder.offerStartup(null, null);
    }

    @Test
    void adoptPropertySourceAndConsumeStartup() {
        Map<String, Object> source = new ConcurrentHashMap<>();
        ConfigPropertySource propertySource = new ConfigPropertySource(source);
        ConfigSnapshotHolder.offerStartup(List.of(
            new ConfigSnapshot("k1", "v1", ConfigType.STRING),
            new ConfigSnapshot("k2", "2", ConfigType.INT)), propertySource);
        ConfigSnapshotHolder holder = new ConfigSnapshotHolder();
        holder.afterPropertiesSet();
        assertSame(source, holder.valueView());
        assertEquals("v1", holder.valueView().get("k1"));
        assertEquals(ConfigType.INT, holder.get("k2").orElseThrow().getType());
        assertTrue(holder.isAdopted(), "adopt 属性源后标记为已装载");
        assertNull(ConfigSnapshotHolder.takeStartupSnapshots(), "启动快照应被消费清空");
        assertNull(ConfigSnapshotHolder.takeStartupPropertySource(), "启动属性源应被消费清空");
    }

    @Test
    void noStartupShouldKeepEmpty() {
        ConfigSnapshotHolder holder = new ConfigSnapshotHolder();
        holder.afterPropertiesSet();
        assertFalse(holder.isAdopted(), "无启动属性源未装载");
        assertTrue(holder.get("x").isEmpty());
        assertTrue(holder.valueView().isEmpty());
    }

    @Test
    void startupWithoutPropertySourceShouldLoadButNotAdopt() {
        ConfigSnapshotHolder.offerStartup(
            List.of(new ConfigSnapshot("k1", "v1", ConfigType.STRING)), null);
        ConfigSnapshotHolder holder = new ConfigSnapshotHolder();
        holder.afterPropertiesSet();
        assertFalse(holder.isAdopted(), "仅暂存快照无属性源不视为已装载");
        assertEquals("v1", holder.get("k1").orElseThrow().getValue(), "启动快照仍被消费填充");
        assertEquals("v1", holder.valueView().get("k1"));
    }

    @Test
    void loadAllShouldReplaceAll() {
        ConfigSnapshotHolder holder = new ConfigSnapshotHolder();
        holder.loadAll(List.of(new ConfigSnapshot("old", "v", ConfigType.STRING)));
        holder.loadAll(List.of(new ConfigSnapshot("k1", "v1", ConfigType.STRING)));
        assertFalse(holder.valueView().containsKey("old"));
        assertTrue(holder.valueView().containsKey("k1"));
        assertEquals(1, holder.valueView().size());
    }

}
