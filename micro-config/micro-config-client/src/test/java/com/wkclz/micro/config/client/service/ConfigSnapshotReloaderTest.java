package com.wkclz.micro.config.client.service;

import com.wkclz.micro.config.client.bean.constant.ConfigConstants;
import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.config.ConfigPropertySource;
import com.wkclz.micro.config.client.config.ConfigSnapshotLoader;
import com.wkclz.micro.config.client.testsupport.ConfigTestDb;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 重拉器：未 adopt 跳过、库快照一致无变更不替换、新增/修改/删除 diff 全量替换、查库失败保留旧快照
 */
class ConfigSnapshotReloaderTest {

    private final ConfigSnapshotHolder holder = new ConfigSnapshotHolder();
    private final ConfigSnapshotLoader loader = new ConfigSnapshotLoader();
    private final ConfigSnapshotReloader reloader = new ConfigSnapshotReloader();

    @AfterEach
    void cleanup() {
        ConfigSnapshotHolder.offerStartup(null, null);
    }

    private Environment environment(String url) {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty(ConfigConstants.DATASOURCE_URL, url);
        environment.setProperty(ConfigConstants.DATASOURCE_USERNAME, "sa");
        environment.setProperty(ConfigConstants.DATASOURCE_PASSWORD, "");
        return environment;
    }

    /**
     * 经启动期暂存装配 holder（adopt 属性源 + 填充快照），同 EPP 启动链路
     */
    private void adoptStartup(List<ConfigSnapshot> startup) {
        ConfigPropertySource propertySource = new ConfigPropertySource(new ConcurrentHashMap<>());
        ConfigSnapshotHolder.offerStartup(startup, propertySource);
        holder.afterPropertiesSet();
        assertTrue(holder.isAdopted(), "前置：holder 已 adopt 启动期属性源");
    }

    private ConfigSnapshotReloader reloader(String url) {
        ReflectionTestUtils.setField(reloader, "holder", holder);
        ReflectionTestUtils.setField(reloader, "loader", loader);
        ReflectionTestUtils.setField(reloader, "environment", environment(url));
        return reloader;
    }

    @Test
    void notAdoptedShouldSkip() {
        holder.afterPropertiesSet();
        String url = "jdbc:h2:mem:cfg_reload_noadopt;DB_CLOSE_DELAY=-1";
        ConfigTestDb.insertWithTable(url, new ConfigTestDb.Item("cfg.a", "v", "STRING", 0));
        assertTrue(reloader(url).reload().isEmpty());
        assertTrue(holder.get("cfg.a").isEmpty(), "未装载时跳过刷新，快照不被填充");
    }

    @Test
    void diffShouldDetectAddUpdateAndRemove() {
        String url = "jdbc:h2:mem:cfg_reload_diff;DB_CLOSE_DELAY=-1";
        ConfigTestDb.insertWithTable(url,
            new ConfigTestDb.Item("cfg.keep", "v1", "STRING", 0),
            new ConfigTestDb.Item("cfg.upd", "old", "STRING", 0),
            new ConfigTestDb.Item("cfg.del", "v", "STRING", 0));
        adoptStartup(List.of(
            new ConfigSnapshot("cfg.keep", "v1", ConfigType.STRING),
            new ConfigSnapshot("cfg.upd", "old", ConfigType.STRING),
            new ConfigSnapshot("cfg.del", "v", ConfigType.STRING)));
        assertTrue(reloader(url).reload().isEmpty(), "库与快照一致无变更");

        ConfigTestDb.insertWithTable(url,
            new ConfigTestDb.Item("cfg.keep", "v1", "STRING", 0),
            new ConfigTestDb.Item("cfg.upd", "new", "STRING", 0),
            new ConfigTestDb.Item("cfg.add", "added", "STRING", 0));
        Set<String> changed = reloader(url).reload();
        assertEquals(Set.of("cfg.upd", "cfg.del", "cfg.add"), changed, "修改/删除/新增均计为变更");
        assertEquals("new", holder.get("cfg.upd").orElseThrow().getValue());
        assertTrue(holder.get("cfg.del").isEmpty(), "已删除 key 从快照移除");
        assertEquals("added", holder.valueView().get("cfg.add"), "活跃值视图同步更新");
    }

    @Test
    void noDiffShouldNotReplaceSnapshots() {
        String url = "jdbc:h2:mem:cfg_reload_nodiff;DB_CLOSE_DELAY=-1";
        ConfigTestDb.insertWithTable(url, new ConfigTestDb.Item("cfg.same", "v", "STRING", 0));
        adoptStartup(List.of(new ConfigSnapshot("cfg.same", "v", ConfigType.STRING)));
        assertTrue(reloader(url).reload().isEmpty());
        Optional<ConfigSnapshot> before = holder.get("cfg.same");
        assertTrue(reloader(url).reload().isEmpty());
        assertSame(before.orElseThrow(), holder.get("cfg.same").orElseThrow(), "无变更不重建快照实例");
    }

    @Test
    void dbFailureShouldKeepOldSnapshot() {
        adoptStartup(List.of(new ConfigSnapshot("cfg.old", "v", ConfigType.STRING)));
        assertTrue(reloader("jdbc:notexist:db").reload().isEmpty());
        assertEquals("v", holder.get("cfg.old").orElseThrow().getValue(), "查库失败保留旧快照");
        assertEquals("v", holder.valueView().get("cfg.old"));
    }

}
