package com.wkclz.micro.ds.client.service;

import com.wkclz.micro.ds.client.api.DsApi;
import com.wkclz.micro.ds.client.mapper.DsRoutingTestMapper;
import com.wkclz.micro.ds.testsupport.DsClientTestApplication;
import com.wkclz.micro.ds.testsupport.DsTestDb;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 空闲回收线程：独立属性启动上下文验证定时回收与 idle-seconds=0 不启动回收
 */
class DsPoolEvictScheduleTest {

    @Test
    void scheduledEvictorShouldReclaimIdlePoolAsDaemon() throws Exception {
        try (ConfigurableApplicationContext context = start("micro-ds.idle-seconds=1", "micro-ds.evict-interval-seconds=1")) {
            JdbcTemplate dsJdbc = DsTestDb.dsJdbc();
            DsTestDb.ensureItemTable(dsJdbc);
            dsJdbc.update("delete from t_item");
            DsTestDb.insertSource(context.getBean(JdbcTemplate.class), "h2_ro", "只读库", 1, 1);
            DsApi dsApi = context.getBean(DsApi.class);
            DsRoutingTestMapper mapper = context.getBean(DsRoutingTestMapper.class);

            assertEquals(0L, dsApi.use("h2_ro", () -> mapper.count()));
            assertTrue(dsApi.pooled("h2_ro"));
            Thread evictThread = Thread.getAllStackTraces().keySet().stream()
                .filter(t -> "ds-evict".equals(t.getName()) && t.isAlive()).findFirst().orElseThrow();
            assertTrue(evictThread.isDaemon());

            long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(10);
            while (dsApi.pooled("h2_ro") && System.currentTimeMillis() < deadline) {
                TimeUnit.MILLISECONDS.sleep(200);
            }
            assertFalse(dsApi.pooled("h2_ro"), "空闲超过阈值后应被回收线程销毁");

            // 回收后再次使用自动重建
            assertEquals(0L, dsApi.use("h2_ro", () -> mapper.count()));
            assertTrue(dsApi.pooled("h2_ro"));
        }
    }

    @Test
    void idleZeroShouldNotStartEvictor() {
        int before = evictThreadCount();
        try (ConfigurableApplicationContext context = start("micro-ds.idle-seconds=0")) {
            assertEquals(before, evictThreadCount());
        }
    }

    private static ConfigurableApplicationContext start(String... properties) {
        String[] all = new String[properties.length + 1];
        all[0] = "spring.main.banner-mode=off";
        System.arraycopy(properties, 0, all, 1, properties.length);
        return new SpringApplicationBuilder(DsClientTestApplication.class)
            .web(WebApplicationType.NONE)
            .properties(all)
            .run();
    }

    private static int evictThreadCount() {
        return (int) Thread.getAllStackTraces().keySet().stream()
            .filter(t -> "ds-evict".equals(t.getName()) && t.isAlive()).count();
    }

}
