package com.wkclz.micro.config.client.refresh;

import com.wkclz.micro.config.client.service.ConfigSnapshotReloader;
import com.wkclz.micro.config.client.testsupport.ConfigClientTestApplication;
import com.wkclz.micro.config.client.testsupport.ConfigTestDb;
import com.wkclz.micro.config.client.testsupport.ValueHolderBean;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 轮询兜底：端到端以 SpringApplication 手动启动（禁用 @SpringBootTest，同 ConfigClientStartupTest 约束），
 * 覆盖 <=0 关闭、0.1s 短间隔自拉刷新 @Value、上下文关闭销毁轮询线程；
 * 调度分支（非法配置回退默认值、异常不打断后续轮询、destroy 超时/中断）以纯单测覆盖
 */
class ConfigPollingRefresherTest {

    @Test
    void zeroIntervalShouldNotStartScheduler() {
        String url = "jdbc:h2:mem:cfg_poll_off;DB_CLOSE_DELAY=-1";
        ConfigTestDb.insertWithTable(url, new ConfigTestDb.Item("cfg.it", "from-db", "STRING", 0));
        ConfigurableApplicationContext context = start(url, "0");
        try {
            ConfigPollingRefresher refresher = context.getBean(ConfigPollingRefresher.class);
            assertNull(ReflectionTestUtils.getField(refresher, "scheduler"), "间隔 <=0 不启动轮询线程");
            refresher.destroy();
        } finally {
            context.close();
        }
    }

    @Test
    void shortIntervalShouldPollAndRefreshValue() throws InterruptedException {
        String url = "jdbc:h2:mem:cfg_poll_refresh;DB_CLOSE_DELAY=-1";
        ConfigTestDb.insertWithTable(url, new ConfigTestDb.Item("cfg.it", "from-db", "STRING", 0));
        ConfigurableApplicationContext context = start(url, "0.1");
        try {
            ValueHolderBean bean = context.getBean(ValueHolderBean.class);
            assertEquals("from-db", bean.getConfigValue(), "启动期 @Value 直读 DB 配置");
            // 模拟事件丢失：仅改库不发信号，下一轮轮询自拉追平并刷新注入点
            ConfigTestDb.insertWithTable(url, new ConfigTestDb.Item("cfg.it", "polled", "STRING", 0));
            awaitValue(bean::getConfigValue, "polled", "轮询 diff 非空后刷新 @Value");
        } finally {
            context.close();
        }
    }

    @Test
    void closeShouldShutdownScheduler() {
        String url = "jdbc:h2:mem:cfg_poll_close;DB_CLOSE_DELAY=-1";
        ConfigTestDb.insertWithTable(url, new ConfigTestDb.Item("cfg.it", "from-db", "STRING", 0));
        ConfigurableApplicationContext context = start(url, "1");
        ConfigPollingRefresher refresher = context.getBean(ConfigPollingRefresher.class);
        ScheduledExecutorService scheduler = scheduler(refresher);
        assertNotNull(scheduler, "间隔 >0 启动轮询线程");
        context.close();
        assertTrue(scheduler.isShutdown(), "上下文关闭经 destroy 关闭轮询线程");
    }

    @Test
    void missingIntervalShouldUseDefault() {
        ConfigPollingRefresher refresher = newRefresher(new MockEnvironment(),
            mock(ConfigSnapshotReloader.class), mock(ConfigRefreshListener.class));
        refresher.afterPropertiesSet();
        ScheduledExecutorService scheduler = scheduler(refresher);
        assertNotNull(scheduler, "未配置时按默认间隔启动");
        refresher.destroy();
        assertTrue(scheduler.isShutdown());
    }

    @Test
    void invalidIntervalShouldFallbackToDefault() {
        ConfigPollingRefresher refresher = newRefresher(environment("abc"),
            mock(ConfigSnapshotReloader.class), mock(ConfigRefreshListener.class));
        refresher.afterPropertiesSet();
        assertNotNull(scheduler(refresher), "非法配置按默认间隔启动");
        refresher.destroy();
    }

    @Test
    void pollFailureShouldNotBreakNextRound() {
        ConfigSnapshotReloader reloader = mock(ConfigSnapshotReloader.class);
        ConfigRefreshListener listener = mock(ConfigRefreshListener.class);
        when(reloader.reload())
            .thenThrow(new RuntimeException("db down"))
            .thenReturn(Set.of("cfg.it"));
        ConfigPollingRefresher refresher = newRefresher(new MockEnvironment(), reloader, listener);
        refresher.poll();
        refresher.poll();
        verify(listener).refresh(Set.of("cfg.it"));
    }

    @Test
    void destroyShouldShutdownNowWhenAwaitTimeout() throws InterruptedException {
        ConfigPollingRefresher refresher = new ConfigPollingRefresher();
        ScheduledExecutorService scheduler = mock(ScheduledExecutorService.class);
        when(scheduler.awaitTermination(anyLong(), any(TimeUnit.class))).thenReturn(false);
        ReflectionTestUtils.setField(refresher, "scheduler", scheduler);
        refresher.destroy();
        verify(scheduler).shutdownNow();
    }

    @Test
    void destroyShouldRestoreInterruptFlag() throws InterruptedException {
        ConfigPollingRefresher refresher = new ConfigPollingRefresher();
        ScheduledExecutorService scheduler = mock(ScheduledExecutorService.class);
        when(scheduler.awaitTermination(anyLong(), any(TimeUnit.class))).thenThrow(new InterruptedException());
        ReflectionTestUtils.setField(refresher, "scheduler", scheduler);
        refresher.destroy();
        verify(scheduler).shutdownNow();
        assertTrue(Thread.interrupted(), "捕获中断后恢复中断标记（读取即清除）");
        assertFalse(Thread.interrupted());
    }

    /**
     * 手动启动测试上下文（client 经自动配置装配，与宿主引入方式一致）
     */
    private ConfigurableApplicationContext start(String url, String interval) {
        return new SpringApplicationBuilder(ConfigClientTestApplication.class)
            .web(WebApplicationType.NONE)
            .properties("spring.main.banner-mode=off",
                "spring.datasource.url=" + url,
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "micro-config.refresh-interval=" + interval)
            .run();
    }

    private ConfigPollingRefresher newRefresher(Environment environment,
                                                ConfigSnapshotReloader reloader, ConfigRefreshListener listener) {
        ConfigPollingRefresher refresher = new ConfigPollingRefresher();
        ReflectionTestUtils.setField(refresher, "environment", environment);
        ReflectionTestUtils.setField(refresher, "reloader", reloader);
        ReflectionTestUtils.setField(refresher, "listener", listener);
        return refresher;
    }

    private Environment environment(String interval) {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("micro-config.refresh-interval", interval);
        return environment;
    }

    private ScheduledExecutorService scheduler(ConfigPollingRefresher refresher) {
        return (ScheduledExecutorService) ReflectionTestUtils.getField(refresher, "scheduler");
    }

    /**
     * 轮询断言：最多等待 5s，每 50ms 检查一次
     */
    private static void awaitValue(Supplier<String> actual, String expected, String message)
        throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000;
        while (!expected.equals(actual.get()) && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }
        assertEquals(expected, actual.get(), message);
    }

}
