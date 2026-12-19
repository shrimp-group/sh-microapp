package com.wkclz.micro.ds.client.service;

import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.creator.DefaultDataSourceCreator;
import com.baomidou.dynamic.datasource.exception.ErrorCreateDataSourceException;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.config.DsClientConfig;
import com.wkclz.micro.ds.client.helper.DsPasswordHelper;
import com.wkclz.micro.ds.client.mapper.DsSourceReadMapper;
import com.wkclz.micro.ds.testsupport.DsClientTestApplication;
import com.wkclz.micro.ds.testsupport.DsTestDb;
import com.wkclz.micro.ds.testsupport.H2DsSourceLoader;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 建池韧性测试：异步建池 + 限时等待（超时复用、0 值同步、中断、专用线程）、失败熔断冷却、容量上限与 LRU 淘汰。
 * 以 SpringApplication 手动启动而非 @SpringBootTest（原因见 DsRoutingConfigTest）；
 * 各用例独立构建 DsPoolManager 实例并注入上下文 Bean（同 DsPoolManagerTest 旧锁并发窗口的做法）
 */
class DsPoolResilienceTest {

    private static ConfigurableApplicationContext context;

    private static JdbcTemplate mainJdbc;

    private static ExecutorService workers;

    @BeforeAll
    static void startContext() {
        context = new SpringApplicationBuilder(DsClientTestApplication.class)
            .web(WebApplicationType.NONE)
            .properties("spring.main.banner-mode=off")
            .run();
        mainJdbc = new JdbcTemplate(context.getBean("dataSource", javax.sql.DataSource.class));
        workers = Executors.newCachedThreadPool();
    }

    @AfterAll
    static void closeContext() {
        context.close();
        workers.shutdownNow();
    }

    @BeforeEach
    void cleanTable() {
        mainJdbc.update("delete from ds_source");
    }

    @Test
    void slowCreateShouldTimeoutAndReusePendingResultWithoutReload() throws Exception {
        insert("h2_slow", "慢库", 0, 1);
        CountDownLatch loadStarted = new CountDownLatch(1);
        CountDownLatch releaseLoad = new CountDownLatch(1);
        AtomicInteger loads = new AtomicInteger();
        H2DsSourceLoader loader = new H2DsSourceLoader() {
            @Override
            public DsSource load(String dsCode) {
                loads.incrementAndGet();
                loadStarted.countDown();
                awaitQuietly(releaseLoad);
                return super.load(dsCode);
            }
        };
        injectLoader(loader);
        DsPoolManager manager = manager(loader, config(1, 0, 0));

        long start = System.currentTimeMillis();
        Future<DsPoolEntry> first = workers.submit(() -> manager.acquire("h2_slow"));
        assertTrue(loadStarted.await(5, TimeUnit.SECONDS));
        ExecutionException timeout = assertThrows(ExecutionException.class, () -> first.get(10, TimeUnit.SECONDS));
        long elapsed = System.currentTimeMillis() - start;
        assertInstanceOf(ValidationException.class, timeout.getCause());
        assertEquals("数据源[h2_slow]建池超时(>1s)，请稍后重试", timeout.getCause().getMessage());
        assertTrue(elapsed < 3000, "超时应快速返回，不阻塞至建池完成");
        assertFalse(manager.pooled("h2_slow"), "超时时刻建池尚未完成");
        assertTrue(releaseLoad.getCount() > 0, "建池任务超时后继续执行不取消");
        assertEquals(1, loads.get());

        // 超时后再次访问复用进行中的建池任务，连接信息仅查询一次
        workers.submit(() -> {
            TimeUnit.MILLISECONDS.sleep(300);
            releaseLoad.countDown();
            return null;
        });
        DsPoolEntry entry = manager.acquire("h2_slow");
        assertEquals(1, entry.getRefCount());
        assertTrue(manager.pooled("h2_slow"));
        assertEquals(1, loads.get(), "复用建池结果，不二次查库");
        assertEquals(1, loader.loadCount());

        manager.release(entry);
        manager.refresh("h2_slow");
    }

    @Test
    void zeroWaitTimeoutShouldAwaitCompletionSynchronously() throws Exception {
        insert("h2_zero", "零超时库", 0, 1);
        CountDownLatch loadStarted = new CountDownLatch(1);
        CountDownLatch releaseLoad = new CountDownLatch(1);
        AtomicReference<String> loadThread = new AtomicReference<>();
        H2DsSourceLoader loader = new H2DsSourceLoader() {
            @Override
            public DsSource load(String dsCode) {
                loadThread.set(Thread.currentThread().getName());
                loadStarted.countDown();
                awaitQuietly(releaseLoad);
                return super.load(dsCode);
            }
        };
        injectLoader(loader);
        DsPoolManager manager = manager(loader, config(0, 0, 0));

        Future<DsPoolEntry> first = workers.submit(() -> manager.acquire("h2_zero"));
        assertTrue(loadStarted.await(5, TimeUnit.SECONDS));
        TimeUnit.MILLISECONDS.sleep(200);
        releaseLoad.countDown();
        DsPoolEntry entry = first.get(10, TimeUnit.SECONDS);
        assertEquals(1, entry.getRefCount());
        assertTrue(manager.pooled("h2_zero"));
        assertEquals(1, loader.loadCount());
        assertTrue(loadThread.get().startsWith("ds-create-"), "建池任务应在专用线程池执行");

        manager.release(entry);
        manager.refresh("h2_zero");
    }

    @Test
    void creatorThreadsShouldBeDaemon() {
        Thread creator = Thread.getAllStackTraces().keySet().stream()
            .filter(t -> t.getName().startsWith("ds-create-") && t.isAlive()).findFirst().orElseThrow();
        assertTrue(creator.isDaemon());
    }

    @Test
    void interruptedWaitShouldRestoreFlagAndKeepTaskRunning() throws Exception {
        insert("h2_int", "中断库", 0, 1);
        CountDownLatch loadStarted = new CountDownLatch(1);
        CountDownLatch releaseLoad = new CountDownLatch(1);
        AtomicInteger loads = new AtomicInteger();
        H2DsSourceLoader loader = new H2DsSourceLoader() {
            @Override
            public DsSource load(String dsCode) {
                loads.incrementAndGet();
                loadStarted.countDown();
                awaitQuietly(releaseLoad);
                return super.load(dsCode);
            }
        };
        injectLoader(loader);
        DsPoolManager manager = manager(loader, config(60, 0, 0));

        AtomicReference<Thread> waiter = new AtomicReference<>();
        ExecutorService single = Executors.newSingleThreadExecutor();
        try {
            Future<DsPoolEntry> task = single.submit(() -> {
                waiter.set(Thread.currentThread());
                return manager.acquire("h2_int");
            });
            assertTrue(loadStarted.await(5, TimeUnit.SECONDS));
            waiter.get().interrupt();
            ExecutionException interrupted = assertThrows(ExecutionException.class, () -> task.get(10, TimeUnit.SECONDS));
            assertInstanceOf(ValidationException.class, interrupted.getCause());
            assertEquals("数据源[h2_int]建池等待被中断", interrupted.getCause().getMessage());

            // 中断不取消建池任务，完成后结果可复用
            releaseLoad.countDown();
            DsPoolEntry entry = manager.acquire("h2_int");
            assertEquals(1, entry.getRefCount());
            assertEquals(1, loader.loadCount());
            manager.release(entry);
        } finally {
            single.shutdownNow();
        }
        manager.refresh("h2_int");
    }

    @Test
    void createFailureShouldCooldownFastAndRecoverAfterExpire() {
        insert(H2DsSourceLoader.BAD_CODE, "坏库", 0, 1);
        H2DsSourceLoader loader = loader();
        DsPoolManager manager = manager(loader, config(5, 30, 0));

        assertThrows(ErrorCreateDataSourceException.class, () -> manager.acquire(H2DsSourceLoader.BAD_CODE));
        assertEquals(1, loader.loadCount());

        // 冷却期内快速失败：不查库不建池
        long start = System.currentTimeMillis();
        Exception cooldown = assertThrows(ValidationException.class, () -> manager.acquire(H2DsSourceLoader.BAD_CODE));
        assertTrue(cooldown.getMessage().startsWith("数据源[bad_db]建池失败冷却中，剩余"));
        assertTrue(System.currentTimeMillis() - start < 100, "冷却期内应立即失败");
        assertEquals(1, loader.loadCount(), "冷却期内不触发查库");

        // 冷却结束恢复正常查库建池流程（bad_db 仍建池失败）
        cooldownStart(manager, H2DsSourceLoader.BAD_CODE, System.currentTimeMillis() - 60_000L);
        assertThrows(ErrorCreateDataSourceException.class, () -> manager.acquire(H2DsSourceLoader.BAD_CODE));
        assertEquals(2, loader.loadCount(), "冷却结束后恢复正常流程");
    }

    @Test
    void cooldownDisabledShouldRetryImmediatelyAndSuccessShouldClearRecord() {
        // failure-cooldown-seconds=0：失败不冷却，行为与现状一致
        insert(H2DsSourceLoader.BAD_CODE, "坏库", 0, 1);
        H2DsSourceLoader badLoader = loader();
        DsPoolManager disabled = manager(badLoader, config(5, 0, 0));
        assertThrows(ErrorCreateDataSourceException.class, () -> disabled.acquire(H2DsSourceLoader.BAD_CODE));
        assertThrows(ErrorCreateDataSourceException.class, () -> disabled.acquire(H2DsSourceLoader.BAD_CODE));
        assertEquals(2, badLoader.loadCount(), "关闭熔断后失败不冷却");

        // 冷却结束建池成功即清除冷却记录
        insert("h2_ok", "好库", 0, 1);
        H2DsSourceLoader okLoader = loader();
        DsPoolManager enabled = manager(okLoader, config(5, 30, 0));
        cooldownStart(enabled, "h2_ok", System.currentTimeMillis() - 60_000L);
        DsPoolEntry entry = enabled.acquire("h2_ok");
        assertEquals(1, entry.getRefCount());
        assertFalse(cooldowns(enabled).containsKey("h2_ok"), "建池成功应清除冷却记录");

        enabled.release(entry);
        enabled.refresh("h2_ok");
        disabled.refresh(H2DsSourceLoader.BAD_CODE);
    }

    @Test
    void capacityLimitShouldEvictLeastRecentlyUsed() {
        insert("h2_lru_a", "A 库", 0, 1);
        insert("h2_lru_b", "B 库", 0, 1);
        insert("h2_lru_c", "C 库", 0, 1);
        insert("h2_lru_d", "D 库", 0, 1);
        H2DsSourceLoader loader = loader();
        DynamicRoutingDataSource routing = context.getBean(DynamicRoutingDataSource.class);
        DsPoolManager manager = manager(loader, config(5, 0, 2));

        DsPoolEntry oldA = acquireAndRelease(manager, "h2_lru_a", 1000L);
        acquireAndRelease(manager, "h2_lru_d", 2000L);
        // 第三个编码：容量 2 → 淘汰最久未访问的 A
        DsPoolEntry b = manager.acquire("h2_lru_b");
        assertEquals(1, b.getRefCount());
        assertFalse(routing.getDataSources().containsKey("h2_lru_a"), "最久未访问的 A 应被淘汰");
        assertTrue(routing.getDataSources().containsKey("h2_lru_d"));
        assertTrue(routing.getDataSources().containsKey("h2_lru_b"));
        assertEquals(3, loader.loadCount());

        // 第四个编码：淘汰 D
        DsPoolEntry c = manager.acquire("h2_lru_c");
        assertFalse(routing.getDataSources().containsKey("h2_lru_d"), "D 应被淘汰");
        assertTrue(routing.getDataSources().containsKey("h2_lru_c"));
        assertEquals(4, loader.loadCount());

        // 被淘汰的池再次 use 自动重建（新条目）
        manager.release(b);
        DsPoolEntry newA = manager.acquire("h2_lru_a");
        assertNotSame(oldA, newA);
        assertTrue(routing.getDataSources().containsKey("h2_lru_a"));
        assertEquals(5, loader.loadCount());

        manager.release(c);
        manager.release(newA);
        refreshAll(manager, "h2_lru_a", "h2_lru_b", "h2_lru_c", "h2_lru_d");
    }

    @Test
    void capacityWithAllInflightShouldReject() {
        insert("h2_cap_a", "A 库", 0, 1);
        insert("h2_cap_b", "B 库", 0, 1);
        insert("h2_cap_c", "C 库", 0, 1);
        H2DsSourceLoader loader = loader();
        DynamicRoutingDataSource routing = context.getBean(DynamicRoutingDataSource.class);
        DsPoolManager manager = manager(loader, config(5, 0, 2));

        DsPoolEntry a = manager.acquire("h2_cap_a");
        DsPoolEntry b = manager.acquire("h2_cap_b");
        Exception full = assertThrows(ValidationException.class, () -> manager.acquire("h2_cap_c"));
        assertEquals("动态数据源数量已达上限(2)且无空闲可淘汰", full.getMessage());
        assertEquals(2, loader.loadCount(), "全部在途时不查库不建池");
        assertFalse(routing.getDataSources().containsKey("h2_cap_c"));

        // 释放一个在途引用后可淘汰重建
        manager.release(a);
        DsPoolEntry c = manager.acquire("h2_cap_c");
        assertEquals(1, c.getRefCount());
        assertEquals(3, loader.loadCount());

        manager.release(b);
        manager.release(c);
        refreshAll(manager, "h2_cap_a", "h2_cap_b", "h2_cap_c");
    }

    @Test
    void zeroMaxShouldAllowUnboundedPools() {
        insert("h2_max_a", "A 库", 0, 1);
        insert("h2_max_b", "B 库", 0, 1);
        insert("h2_max_c", "C 库", 0, 1);
        H2DsSourceLoader loader = loader();
        DynamicRoutingDataSource routing = context.getBean(DynamicRoutingDataSource.class);
        DsPoolManager manager = manager(loader, config(5, 0, 0));

        for (String code : new String[]{"h2_max_a", "h2_max_b", "h2_max_c"}) {
            DsPoolEntry entry = manager.acquire(code);
            manager.release(entry);
        }
        assertTrue(routing.getDataSources().containsKey("h2_max_a"));
        assertTrue(routing.getDataSources().containsKey("h2_max_b"));
        assertTrue(routing.getDataSources().containsKey("h2_max_c"));
        assertTrue(manager.pooled("h2_max_a") && manager.pooled("h2_max_b") && manager.pooled("h2_max_c"));
        assertEquals(3, loader.loadCount());

        refreshAll(manager, "h2_max_a", "h2_max_b", "h2_max_c");
    }

    private DsPoolEntry acquireAndRelease(DsPoolManager manager, String dsCode, long lastAccessTime) {
        DsPoolEntry entry = manager.acquire(dsCode);
        manager.release(entry);
        entry.setLastAccessTime(lastAccessTime);
        return entry;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Long> cooldowns(DsPoolManager manager) {
        return (Map<String, Long>) ReflectionTestUtils.getField(manager, "createFailures");
    }

    private void cooldownStart(DsPoolManager manager, String dsCode, long failedAtMillis) {
        cooldowns(manager).put(dsCode, failedAtMillis);
    }

    private void refreshAll(DsPoolManager manager, String... codes) {
        for (String code : codes) {
            manager.refresh(code);
        }
    }

    private H2DsSourceLoader loader() {
        H2DsSourceLoader loader = new H2DsSourceLoader();
        injectLoader(loader);
        return loader;
    }

    private void injectLoader(H2DsSourceLoader loader) {
        ReflectionTestUtils.setField(loader, "sourceReadMapper", context.getBean(DsSourceReadMapper.class));
        ReflectionTestUtils.setField(loader, "passwordHelper", context.getBean(DsPasswordHelper.class));
    }

    private DsPoolManager manager(H2DsSourceLoader loader, DsClientConfig config) {
        DsPoolManager manager = new DsPoolManager();
        ReflectionTestUtils.setField(manager, "sourceLoader", loader);
        ReflectionTestUtils.setField(manager, "dataSourceCreator", context.getBean(DefaultDataSourceCreator.class));
        ReflectionTestUtils.setField(manager, "routingDataSource", context.getBean(DynamicRoutingDataSource.class));
        ReflectionTestUtils.setField(manager, "dsClientConfig", config);
        manager.startCreator();
        return manager;
    }

    private DsClientConfig config(int waitTimeout, int cooldownSeconds, int maxActive) {
        DsClientConfig config = new DsClientConfig();
        config.setCreateWaitTimeout(waitTimeout);
        config.setFailureCooldownSeconds(cooldownSeconds);
        config.setMaxActiveDataSources(maxActive);
        return config;
    }

    private static void insert(String dsCode, String dsName, int readonly, int status) {
        DsTestDb.insertSource(mainJdbc, dsCode, dsName, readonly, status);
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

}
