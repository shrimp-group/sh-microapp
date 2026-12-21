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
 * 快照容器：adopt 启动期属性源值视图（identity）、启动快照消费、update/remove 幂等、全量加载替换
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
        assertNull(ConfigSnapshotHolder.takeStartupSnapshots(), "启动快照应被消费清空");
        assertNull(ConfigSnapshotHolder.takeStartupPropertySource(), "启动属性源应被消费清空");
    }

    @Test
    void noStartupShouldKeepEmpty() {
        ConfigSnapshotHolder holder = new ConfigSnapshotHolder();
        holder.afterPropertiesSet();
        assertTrue(holder.get("x").isEmpty());
        assertTrue(holder.valueView().isEmpty());
    }

    @Test
    void updateShouldBeIdempotentAndRemoveShouldDelete() {
        ConfigSnapshotHolder holder = new ConfigSnapshotHolder();
        holder.update("k", "v1", ConfigType.INT);
        assertEquals("v1", holder.valueView().get("k"));
        assertEquals("v1", holder.get("k").orElseThrow().getValue());
        assertEquals(ConfigType.INT, holder.get("k").orElseThrow().getType());
        holder.update("k", "v2", ConfigType.STRING);
        assertEquals("v2", holder.valueView().get("k"));
        holder.remove("k");
        assertTrue(holder.get("k").isEmpty());
        holder.remove("k");
        holder.remove("not-exist");
        assertFalse(holder.valueView().containsKey("k"));
    }

    @Test
    void loadAllShouldReplaceAll() {
        ConfigSnapshotHolder holder = new ConfigSnapshotHolder();
        holder.update("old", "v", ConfigType.STRING);
        holder.loadAll(List.of(new ConfigSnapshot("k1", "v1", ConfigType.STRING)));
        assertFalse(holder.valueView().containsKey("old"));
        assertTrue(holder.valueView().containsKey("k1"));
        assertEquals(1, holder.valueView().size());
    }

}
