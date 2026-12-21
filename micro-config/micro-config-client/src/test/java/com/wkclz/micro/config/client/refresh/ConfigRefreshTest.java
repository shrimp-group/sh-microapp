package com.wkclz.micro.config.client.refresh;

import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.config.ConfigPropertySource;
import com.wkclz.micro.config.client.config.ConfigSnapshotLoader;
import com.wkclz.micro.config.client.service.ConfigSnapshotHolder;
import com.wkclz.micro.config.client.service.ConfigSnapshotReloader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @Value 动态刷新链路：注入点扫描记录（字段/单参 setter/多占位符、自身与无占位符跳过、代理目标类）、
 * 按变更 keys 刷新命中赋值、删除 key 回退默认值、单条失败不中断、无命中不动；
 * 事件信号 → 重拉 diff → 刷新 的完整链路由 ConfigClientStartupTest 覆盖
 */
class ConfigRefreshTest {

    static class TargetBean {
        @Value("${cfg.refresh}")
        private String field;
        @Value("${cfg.tag:fallback}")
        private String tag;
        @Value("${cfg.multi},${cfg.multi2}")
        private String multi;
        @Value("${cfg.bad}")
        private int bad;
        private Integer num;

        @Value("${cfg.num}")
        void setNum(Integer num) {
            this.num = num;
        }

        String getField() {
            return field;
        }

        String getTag() {
            return tag;
        }

        String getMulti() {
            return multi;
        }

        int getBad() {
            return bad;
        }

        Integer getNum() {
            return num;
        }
    }

    static class PlainBean {
        @Value("plain-text")
        private String constant;
        @Value("plain-two")
        private String constant2;

        @Value("${cfg.multi}")
        void setTwoArgs(String a, String b) {
            // 两个参数，非单参 setter，不记录
        }
    }

    private AnnotationConfigApplicationContext context;
    private ConfigValueProcessor processor;
    private ConfigRefreshListener listener;
    private ConfigSnapshotHolder holder;
    private TargetBean target;

    @BeforeEach
    void setUp() {
        // 模拟 EnvironmentPostProcessor：注册属性源（初始值）并暂存启动快照与属性源
        Map<String, Object> source = new ConcurrentHashMap<>();
        source.put("cfg.refresh", "old-value");
        source.put("cfg.tag", "tag-old");
        source.put("cfg.multi", "multi-a");
        source.put("cfg.multi2", "multi-b");
        source.put("cfg.bad", "1");
        source.put("cfg.num", "42");
        ConfigPropertySource propertySource = new ConfigPropertySource(source);
        context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(propertySource);
        ConfigSnapshotHolder.offerStartup(java.util.List.of(
            new com.wkclz.micro.config.client.bean.dto.ConfigSnapshot("cfg.refresh", "old-value", ConfigType.STRING),
            new com.wkclz.micro.config.client.bean.dto.ConfigSnapshot("cfg.tag", "tag-old", ConfigType.STRING),
            new com.wkclz.micro.config.client.bean.dto.ConfigSnapshot("cfg.multi", "multi-a", ConfigType.STRING),
            new com.wkclz.micro.config.client.bean.dto.ConfigSnapshot("cfg.multi2", "multi-b", ConfigType.STRING),
            new com.wkclz.micro.config.client.bean.dto.ConfigSnapshot("cfg.bad", "1", ConfigType.INT),
            new com.wkclz.micro.config.client.bean.dto.ConfigSnapshot("cfg.num", "42", ConfigType.INT)), propertySource);
        context.register(ConfigSnapshotHolder.class, ConfigSnapshotLoader.class, ConfigSnapshotReloader.class,
            ConfigValueProcessor.class, ConfigRefreshListener.class,
            TargetBean.class, PlainBean.class);
        context.refresh();
        processor = context.getBean(ConfigValueProcessor.class);
        listener = context.getBean(ConfigRefreshListener.class);
        holder = context.getBean(ConfigSnapshotHolder.class);
        target = context.getBean(TargetBean.class);
    }

    @AfterEach
    void tearDown() {
        ConfigSnapshotHolder.offerStartup(null, null);
        context.close();
    }

    @Test
    void startupShouldRecordInjectionPoints() {
        assertEquals("old-value", target.getField());
        assertEquals("tag-old", target.getTag());
        assertEquals("multi-a,multi-b", target.getMulti());
        assertEquals(1, target.getBad());
        assertEquals(42, target.getNum());
        assertEquals(5, processor.springValues().size(), "字段/tag/multi/bad/num 五处注入点");
        assertEquals("old-value", holder.get("cfg.refresh").orElseThrow().getValue(), "快照容器 adopt 属性源后同源填充");
    }

    @Test
    void refreshShouldUpdateHitEntries() {
        holder.loadAll(List.of(
            new ConfigSnapshot("cfg.refresh", "new-value", ConfigType.STRING),
            new ConfigSnapshot("cfg.tag", "tag-new", ConfigType.STRING),
            new ConfigSnapshot("cfg.num", "43", ConfigType.INT),
            new ConfigSnapshot("cfg.multi", "multi-c", ConfigType.STRING),
            new ConfigSnapshot("cfg.multi2", "multi-d", ConfigType.STRING)));
        listener.refresh(Set.of("cfg.refresh", "cfg.tag", "cfg.num", "cfg.multi", "cfg.multi2"));
        assertEquals("new-value", target.getField());
        assertEquals("tag-new", target.getTag());
        assertEquals(43, target.getNum());
        assertEquals("multi-c,multi-d", target.getMulti());
    }

    @Test
    void removedKeyShouldFallbackToDefault() {
        holder.loadAll(List.of(new ConfigSnapshot("cfg.refresh", "v", ConfigType.STRING)));
        listener.refresh(Set.of("cfg.refresh", "cfg.tag"));
        assertEquals("v", target.getField());
        assertEquals("fallback", target.getTag(), "已删除 key 回退默认值");
    }

    @Test
    void refreshFailureShouldNotBreakOthers() {
        holder.loadAll(List.of(
            new ConfigSnapshot("cfg.bad", "not-a-number", ConfigType.INT),
            new ConfigSnapshot("cfg.refresh", "still-updated", ConfigType.STRING)));
        listener.refresh(Set.of("cfg.bad", "cfg.refresh"));
        assertEquals(1, target.getBad(), "转换失败保持旧值");
        assertEquals("still-updated", target.getField(), "失败不中断其他条目");
    }

    @Test
    void noHitKeysShouldDoNothing() {
        listener.refresh(Set.of("other.key"));
        assertEquals("old-value", target.getField());
        assertEquals("tag-old", target.getTag());
    }

    @Test
    void emptyKeysShouldDoNothing() {
        listener.refresh(Set.of());
        assertEquals("old-value", target.getField(), "空变更集合直接返回，不处理注入点");
    }

    @Test
    void processorShouldSkipSelfAndNoPlaceholder() {
        int before = processor.springValues().size();
        processor.postProcessAfterInitialization(processor, "processor");
        PlainBean plain = new PlainBean();
        processor.postProcessAfterInitialization(plain, "plain");
        assertEquals(before, processor.springValues().size(), "自身与无占位符注入点不记录");
    }

    @Test
    void extractKeysShouldParsePlaceholders() {
        assertEquals(Set.of("a", "b"), ConfigValueProcessor.extractKeys("${a},${b:default}"));
        assertEquals(Set.of("a"), ConfigValueProcessor.extractKeys("${a}"));
        assertTrue(ConfigValueProcessor.extractKeys("no-placeholder").isEmpty());
    }

    @Test
    void proxyBeanShouldRefreshSingletonTarget() {
        ProxyFactory factory = new ProxyFactory(target);
        factory.setProxyTargetClass(true);
        Object proxy = factory.getProxy();
        processor.postProcessAfterInitialization(proxy, "targetProxy");
        holder.loadAll(List.of(new ConfigSnapshot("cfg.refresh", "proxy-value", ConfigType.STRING)));
        listener.refresh(Set.of("cfg.refresh"));
        assertEquals("proxy-value", target.getField(), "代理注入点刷新赋值到单例 target");
    }

}
