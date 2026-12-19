package com.wkclz.micro.ds.client.service;

import com.alibaba.druid.pool.DruidDataSource;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.creator.DefaultDataSourceCreator;
import com.baomidou.dynamic.datasource.exception.ErrorCreateDataSourceException;
import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.api.DsApi;
import com.wkclz.micro.ds.client.bean.dto.DsOptionDto;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.config.DsClientConfig;
import com.wkclz.micro.ds.client.interceptor.DsReadOnlyInterceptor;
import com.wkclz.micro.ds.client.mapper.DsRoutingTestMapper;
import com.wkclz.micro.ds.testsupport.DsClientTestApplication;
import com.wkclz.micro.ds.testsupport.DsTestDb;
import com.wkclz.micro.ds.testsupport.H2DsSourceLoader;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.MyBatisSystemException;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 路由内核测试（单上下文）：按编码路由、嵌套、并发首访、无效编码、建池失败、事务内切换、refresh、空闲回收、只读拦截。
 * 以 SpringApplication 手动启动而非 @SpringBootTest（原因见 DsRoutingConfigTest）
 */
class DsPoolManagerTest {

    private static ConfigurableApplicationContext context;

    private static JdbcTemplate mainJdbc;

    private static JdbcTemplate dsJdbc;

    private static ExecutorService workers;

    private DsApi dsApi;

    private DsPoolManager poolManager;

    private DsSourceLoader loader;

    private H2DsSourceLoader h2Loader;

    private DsRoutingTestMapper mapper;

    @BeforeAll
    static void startContext() {
        context = new SpringApplicationBuilder(DsClientTestApplication.class)
            .web(WebApplicationType.NONE)
            .properties("spring.main.banner-mode=off")
            .run();
        mainJdbc = new JdbcTemplate(context.getBean("dataSource", javax.sql.DataSource.class));
        dsJdbc = DsTestDb.dsJdbc();
        DsTestDb.ensureItemTable(dsJdbc);
        workers = Executors.newCachedThreadPool();
    }

    @AfterAll
    static void closeContext() {
        context.close();
        workers.shutdownNow();
    }

    @BeforeEach
    void reset() {
        dsApi = context.getBean(DsApi.class);
        poolManager = context.getBean(DsPoolManager.class);
        loader = context.getBean(DsSourceLoader.class);
        h2Loader = context.getBean(H2DsSourceLoader.class);
        mapper = context.getBean(DsRoutingTestMapper.class);
        mainJdbc.update("delete from ds_source");
        mainJdbc.update("delete from t_item");
        dsJdbc.update("delete from t_item");
        for (String code : List.of("h2_ro", "h2_rw")) {
            if (poolManager.pooled(code)) {
                dsApi.refresh(code);
            }
        }
        h2Loader.resetLoadCount();
    }

    @Test
    void useShouldRouteByCodeWithoutFallback() {
        insert("h2_rw", "读写库", 0, 1);
        insert("h2_ro", "只读库", 1, 1);

        assertEquals(1, dsApi.use("h2_rw", () -> mapper.insert("a")));
        assertEquals(1L, dsApi.use("h2_ro", () -> mapper.count()));
        assertEquals(1L, dsJdbc.queryForObject("select count(*) from t_item", Long.class));
        assertEquals(0L, mainJdbc.queryForObject("select count(*) from t_item", Long.class));
        assertEquals(0L, mapper.count());
        assertNull(DynamicDataSourceContextHolder.peek());
        assertTrue(dsApi.pooled("h2_rw"));
        assertTrue(dsApi.pooled("h2_ro"));
        assertEquals(2, h2Loader.loadCount());
    }

    @Test
    void nestedUseShouldLoadInnerSourceFromMain() {
        insert("h2_rw", "读写库", 0, 1);
        insert("h2_ro", "只读库", 1, 1);

        long outerCount = dsApi.use("h2_ro", () -> {
            long innerCount = dsApi.use("h2_rw", () -> {
                mapper.insert("x");
                return mapper.count();
            });
            assertEquals(1L, innerCount);
            assertEquals("h2_ro", DynamicDataSourceContextHolder.peek());
            return mapper.count();
        });
        assertEquals(1L, outerCount);
        assertEquals(2, h2Loader.loadCount());
        assertNull(DynamicDataSourceContextHolder.peek());
    }

    @Test
    void concurrentFirstAccessShouldCreatePoolOnce() throws Exception {
        insert("h2_rw", "读写库", 0, 1);
        int threads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Long>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return dsApi.use("h2_rw", () -> mapper.count());
                }));
            }
            start.countDown();
            for (Future<Long> future : futures) {
                assertEquals(0L, future.get(10, TimeUnit.SECONDS));
            }
        } finally {
            executor.shutdownNow();
        }
        assertEquals(1, h2Loader.loadCount());
        DsPoolEntry entry = poolManager.acquire("h2_rw");
        assertEquals(1, entry.getRefCount());
        poolManager.release(entry);
    }

    @Test
    void invalidCodeShouldRejectWithoutExecutingAction() {
        insert("off_db", "停用库", 0, 0);
        AtomicBoolean executed = new AtomicBoolean();

        Exception blank = assertThrows(ValidationException.class, () -> dsApi.use(" ", () -> executed.get()));
        assertEquals("数据源编码不能为空", blank.getMessage());
        assertThrows(ValidationException.class, () -> dsApi.use(null, () -> executed.get()));

        Exception missing = assertThrows(ValidationException.class, () -> dsApi.use("not_exist", () -> executed.set(true)));
        assertEquals("数据源[not_exist]不存在或已停用", missing.getMessage());
        Exception disabled = assertThrows(ValidationException.class, () -> dsApi.use("off_db", () -> executed.set(true)));
        assertEquals("数据源[off_db]不存在或已停用", disabled.getMessage());

        assertFalse(executed.get());
        assertNull(DynamicDataSourceContextHolder.peek());
        assertFalse(dsApi.pooled("not_exist"));
        // not_exist 与 off_db 均经主库查询后被拒绝，bad 路径不建池
        assertEquals(2, h2Loader.loadCount());
    }

    @Test
    void createFailureShouldLeaveNoEntry() {
        insert(H2DsSourceLoader.BAD_CODE, "坏库", 0, 1);
        AtomicBoolean executed = new AtomicBoolean();

        assertThrows(ErrorCreateDataSourceException.class, () -> dsApi.use(H2DsSourceLoader.BAD_CODE, () -> executed.set(true)));

        assertFalse(executed.get());
        assertFalse(dsApi.pooled(H2DsSourceLoader.BAD_CODE));
        assertFalse(context.getBean(DynamicRoutingDataSource.class).getDataSources().containsKey(H2DsSourceLoader.BAD_CODE));
        assertNull(DynamicDataSourceContextHolder.peek());
        assertEquals(0L, mapper.count());
    }

    @Test
    void switchInTransactionShouldBeRejected() {
        insert("h2_rw", "读写库", 0, 1);
        TransactionTemplate tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));

        tx.executeWithoutResult(status -> {
            Exception e = assertThrows(ValidationException.class, () -> dsApi.use("h2_rw", () -> mapper.count()));
            assertEquals("事务内禁止切换数据源: null -> h2_rw", e.getMessage());
        });
        // 事务内当前数据源与目标一致时放行
        long inTx = dsApi.use("h2_rw", () -> tx.execute(status -> dsApi.<Long>use("h2_rw", () -> mapper.count())));
        assertEquals(0L, inTx);
        assertNull(DynamicDataSourceContextHolder.peek());
    }

    @Test
    void refreshShouldDestroyOldPoolAfterInflightRelease() throws Exception {
        insert("h2_rw", "读写库", 0, 1);
        dsApi.refresh("h2_rw");
        DynamicRoutingDataSource routing = context.getBean(DynamicRoutingDataSource.class);

        CountDownLatch inFlight = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        Future<Long> task = runInUse("h2_rw", inFlight, finish);
        assertTrue(inFlight.await(5, TimeUnit.SECONDS));
        javax.sql.DataSource oldPool = routing.getDataSource("h2_rw");

        dsApi.refresh("h2_rw");
        assertTrue(dsApi.pooled("h2_rw"), "在途操作未结束时旧池保留");

        finish.countDown();
        assertEquals(0L, task.get(10, TimeUnit.SECONDS));
        assertFalse(dsApi.pooled("h2_rw"));
        assertFalse(routing.getDataSources().containsKey("h2_rw"));
        assertTrue(oldPool.unwrap(DruidDataSource.class).isClosed());

        assertEquals(0L, dsApi.use("h2_rw", () -> mapper.count()));
        assertNotSame(oldPool, routing.getDataSources().get("h2_rw"));
        assertEquals(2, h2Loader.loadCount());
    }

    @Test
    void refreshThenAcquireShouldRebuildAndIgnoreStaleRelease() throws Exception {
        insert("h2_rw", "读写库", 0, 1);
        CountDownLatch inFlight = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        Future<Long> task = runInUse("h2_rw", inFlight, finish);
        assertTrue(inFlight.await(5, TimeUnit.SECONDS));

        dsApi.refresh("h2_rw");
        // 另一线程在失效后 acquire：旧池立即销毁并重建
        DsPoolEntry rebuilt = poolManager.acquire("h2_rw");
        assertFalse(rebuilt.isStale());

        finish.countDown();
        assertEquals(0L, task.get(10, TimeUnit.SECONDS));
        // 在途线程释放的是旧条目，不应计入新条目
        assertEquals(1, rebuilt.getRefCount());
        assertTrue(dsApi.pooled("h2_rw"));
        assertEquals(2, h2Loader.loadCount());

        poolManager.release(rebuilt);
        assertTrue(dsApi.pooled("h2_rw"));
    }

    @Test
    void staleLockHolderShouldRetryOnCurrentLockAndReusePool() throws Exception {
        insert("h2_rw", "读写库", 0, 1);
        CountDownLatch resolved = new CountDownLatch(1);
        CountDownLatch proceed = new CountDownLatch(1);
        CountDownLatch creating = new CountDownLatch(1);
        CountDownLatch releaseCreate = new CountDownLatch(1);
        AtomicBoolean delayOnce = new AtomicBoolean(true);
        // 独立注册表实例：首个 acquire 取到锁对象后延迟进入 monitor，模拟"旧锁持有者延迟进入"窗口
        DsPoolManager delayed = new DsPoolManager() {
            @Override
            Object resolveLock(String dsCode) {
                Object lock = super.resolveLock(dsCode);
                if (delayOnce.getAndSet(false)) {
                    resolved.countDown();
                    awaitQuietly(proceed);
                }
                return lock;
            }
        };
        // 建池期间阻塞，保证旧锁持有者 B 在 C 的临界区内进入旧锁
        H2DsSourceLoader slowLoader = new H2DsSourceLoader() {
            @Override
            public DsSource load(String dsCode) {
                creating.countDown();
                awaitQuietly(releaseCreate);
                return super.load(dsCode);
            }
        };
        ReflectionTestUtils.setField(slowLoader, "sourceReadMapper", ReflectionTestUtils.getField(loader, "sourceReadMapper"));
        ReflectionTestUtils.setField(slowLoader, "passwordHelper", ReflectionTestUtils.getField(loader, "passwordHelper"));
        ReflectionTestUtils.setField(delayed, "dataSourceCreator", context.getBean(DefaultDataSourceCreator.class));
        ReflectionTestUtils.setField(delayed, "routingDataSource", routing());
        ReflectionTestUtils.setField(delayed, "sourceLoader", slowLoader);
        ReflectionTestUtils.setField(delayed, "dsClientConfig", context.getBean(DsClientConfig.class));
        delayed.startCreator();

        // B：取到锁对象后延迟进入 monitor
        Future<DsPoolEntry> holder = workers.submit(() -> delayed.acquire("h2_rw"));
        assertTrue(resolved.await(5, TimeUnit.SECONDS));
        // 销毁流程在持有旧锁时移除锁对象（A），B 尚未进入 monitor
        @SuppressWarnings("unchecked")
        Map<String, Object> locks = (Map<String, Object>) ReflectionTestUtils.getField(delayed, "locks");
        synchronized (locks.get("h2_rw")) {
            locks.remove("h2_rw");
        }
        // C：按新锁对象进入临界区并在建池期间阻塞
        Future<DsPoolEntry> creator = workers.submit(() -> delayed.acquire("h2_rw"));
        assertTrue(creating.await(5, TimeUnit.SECONDS));
        // B 进入旧锁：应复核出锁对象已更换，改在 C 的新锁上等待，而非并行建池
        proceed.countDown();
        TimeUnit.MILLISECONDS.sleep(200);
        releaseCreate.countDown();

        DsPoolEntry created = creator.get(10, TimeUnit.SECONDS);
        DsPoolEntry retried = holder.get(10, TimeUnit.SECONDS);
        assertSame(created, retried, "B 应在当前锁对象上重试并复用 C 建好的池");
        assertEquals(2, created.getRefCount());
        assertEquals(1, slowLoader.loadCount());

        delayed.release(created);
        delayed.release(retried);
        delayed.refresh("h2_rw");
        assertFalse(routing().getDataSources().containsKey("h2_rw"));
    }

    @Test
    void evictIdleShouldDestroyIdlePoolsOnly() {
        insert("h2_ro", "只读库", 1, 1);
        DsPoolEntry entry = poolManager.acquire("h2_ro");
        poolManager.release(entry);
        long idle = System.currentTimeMillis() - 601_000L;

        poolManager.evictIdle();
        assertTrue(dsApi.pooled("h2_ro"), "刚释放的池未超时");

        DsPoolEntry inFlight = poolManager.acquire("h2_ro");
        inFlight.setLastAccessTime(idle);
        poolManager.evictIdle();
        assertTrue(dsApi.pooled("h2_ro"), "在途引用的池不回收");
        poolManager.release(inFlight);

        entry.setLastAccessTime(idle);
        poolManager.evictIdle();
        assertFalse(dsApi.pooled("h2_ro"));

        assertEquals(0L, dsApi.use("h2_ro", () -> mapper.count()));
        assertEquals(2, h2Loader.loadCount());
    }

    @Test
    void readonlyPoolShouldRejectWrites() {
        insert("h2_ro", "只读库", 1, 1);
        insert("h2_rw", "读写库", 0, 1);
        List<Interceptor> interceptors = context.getBean(SqlSessionFactory.class).getConfiguration().getInterceptors();
        DsReadOnlyInterceptor readOnly = interceptors.stream().filter(DsReadOnlyInterceptor.class::isInstance)
            .map(DsReadOnlyInterceptor.class::cast).findFirst().orElseThrow(() -> new AssertionError("只读拦截器应被 MyBatis 自动注册"));
        readOnly.setProperties(new Properties());

        // MyBatis 将拦截器异常包装为 MyBatisSystemException → PersistenceException → ValidationException，框架 ErrorHandler 按原因链解包
        MyBatisSystemException e = assertThrows(MyBatisSystemException.class, () -> dsApi.use("h2_ro", () -> mapper.insert("x")));
        assertEquals("数据源[h2_ro]为只读，禁止写操作", e.getCause().getCause().getMessage());
        assertInstanceOf(ValidationException.class, e.getCause().getCause());
        assertEquals(0L, dsJdbc.queryForObject("select count(*) from t_item", Long.class));
        assertNull(DynamicDataSourceContextHolder.peek());
        assertTrue(dsApi.pooled("h2_ro"));

        // 读写数据源与主库放行
        assertEquals(1, dsApi.use("h2_rw", () -> mapper.insert("y")));
        assertEquals(1, mapper.insert("z"));
        assertEquals(1L, dsJdbc.queryForObject("select count(*) from t_item", Long.class));
        assertEquals(1L, mainJdbc.queryForObject("select count(*) from t_item", Long.class));

        assertTrue(poolManager.isReadonly("h2_ro"));
        assertFalse(poolManager.isReadonly("h2_rw"));
        assertFalse(poolManager.isReadonly("master"));
        assertFalse(poolManager.isReadonly("unknown"));
    }

    @Test
    void runnableOverloadShouldExecuteInVoidContext() {
        insert("h2_rw", "读写库", 0, 1);
        AtomicBoolean ran = new AtomicBoolean();
        dsApi.use("h2_rw", () -> ran.set(true));
        assertTrue(ran.get());
    }

    @Test
    void optionsAndPooledShouldReflectRegistry() {
        insert("h2_ro", "只读库", 1, 1);
        insert("h2_rw", "读写库", 0, 1);
        insert("off_db", "停用库", 0, 0);
        assertFalse(dsApi.pooled("h2_rw"));

        List<DsOptionDto> options = dsApi.options();
        assertEquals(List.of("h2_ro", "h2_rw"), options.stream().map(DsOptionDto::getDsCode).toList());
        assertEquals("只读库", options.get(0).getDsName());
        assertEquals(1, options.get(0).getReadonly());
        assertEquals(0, options.get(1).getReadonly());

        dsApi.use("h2_rw", () -> mapper.count());
        assertTrue(dsApi.pooled("h2_rw"));
    }

    @Test
    void codeConflictingWithPrimaryShouldBeRejected() {
        insert("master", "主库冲突", 0, 1);
        Exception e = assertThrows(ValidationException.class, () -> dsApi.use("master", () -> mapper.count()));
        assertEquals("数据源编码[master]与主库编码冲突", e.getMessage());
        assertFalse(dsApi.pooled("master"));
        assertNull(DynamicDataSourceContextHolder.peek());
    }

    @Test
    void actionFailureShouldPropagateAndRestoreContext() {
        insert("h2_rw", "读写库", 0, 1);
        IllegalStateException boom = new IllegalStateException("boom");
        assertSame(boom, assertThrows(IllegalStateException.class, () -> dsApi.use("h2_rw", () -> {
            throw boom;
        })));
        assertNull(DynamicDataSourceContextHolder.peek());
        DsPoolEntry entry = poolManager.acquire("h2_rw");
        assertEquals(1, entry.getRefCount(), "异常路径同样释放引用");
        poolManager.release(entry);
    }

    @Test
    void loaderShouldSuspendAndRestoreRoutingStack() {
        insert("h2_rw", "读写库", 0, 1);
        DynamicDataSourceContextHolder.push("outer");
        DynamicDataSourceContextHolder.push("inner");
        try {
            assertEquals("h2_rw", loader.load("h2_rw").getDsCode());
            assertEquals(1, loader.loadEnabled().size());
            assertEquals("inner", DynamicDataSourceContextHolder.peek());
            DynamicDataSourceContextHolder.poll();
            assertEquals("outer", DynamicDataSourceContextHolder.peek());
        } finally {
            DynamicDataSourceContextHolder.clear();
        }
        assertNull(DynamicDataSourceContextHolder.peek());
    }

    private static DynamicRoutingDataSource routing() {
        return context.getBean(DynamicRoutingDataSource.class);
    }

    private Future<Long> runInUse(String dsCode, CountDownLatch inFlight, CountDownLatch finish) {
        return workers.submit(() -> dsApi.use(dsCode, () -> {
            inFlight.countDown();
            awaitQuietly(finish);
            return mapper.count();
        }));
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void insert(String dsCode, String dsName, int readonly, int status) {
        DsTestDb.insertSource(mainJdbc, dsCode, dsName, readonly, status);
    }

}
