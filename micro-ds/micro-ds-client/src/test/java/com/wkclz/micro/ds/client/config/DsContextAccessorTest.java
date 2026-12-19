package com.wkclz.micro.ds.client.config;

import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;
import com.wkclz.micro.ds.client.api.DsApi;
import com.wkclz.micro.ds.client.bean.constant.DsConstants;
import com.wkclz.micro.ds.testsupport.DsClientTestApplication;
import com.wkclz.micro.ds.testsupport.DsTestDb;
import io.micrometer.context.ContextRegistry;
import io.micrometer.context.ContextSnapshot;
import io.micrometer.context.ThreadLocalAccessor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 跨线程上下文传递测试：快照-恢复-清理语义（@Async / Boot task executor 链路核心即 ContextSnapshot.setThreadLocals + Scope.close），
 * 以及注册同 key 防重与注销防御。
 * 以 SpringApplication 手动启动而非 @SpringBootTest（原因见 DsRoutingConfigTest）
 */
class DsContextAccessorTest {

    private static ConfigurableApplicationContext context;

    private static JdbcTemplate mainJdbc;

    private static ExecutorService workers;

    private DsApi dsApi;

    private DsContextAccessor accessor;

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
    void reset() {
        dsApi = context.getBean(DsApi.class);
        accessor = context.getBean(DsContextAccessor.class);
        DynamicDataSourceContextHolder.clear();
        mainJdbc.update("delete from ds_source");
    }

    @Test
    void snapshotShouldRestoreStackInNewThreadAndClearAfterScope() throws Exception {
        DsTestDb.insertSource(mainJdbc, "h2_rw", "读写库", 0, 1);
        ContextSnapshot snapshot = dsApi.<ContextSnapshot>use("h2_rw", () -> ContextSnapshot.captureAll());
        AtomicReference<String> inTask = new AtomicReference<>();
        AtomicReference<String> afterScope = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);

        workers.submit(() -> {
            try (ContextSnapshot.Scope scope = snapshot.setThreadLocals()) {
                inTask.set(DynamicDataSourceContextHolder.peek());
            }
            afterScope.set(DynamicDataSourceContextHolder.peek());
            done.countDown();
        });
        assertTrue(done.await(5, TimeUnit.SECONDS));
        assertEquals("h2_rw", inTask.get(), "新线程恢复路由栈顶编码");
        assertNull(afterScope.get(), "scope 关闭后该线程上下文清理，不污染池线程复用");
        assertNull(DynamicDataSourceContextHolder.peek(), "提交线程不受影响");
        assertTrue(dsApi.pooled("h2_rw"));
    }

    @Test
    void emptyStackSnapshotShouldLeaveNewThreadUnrouted() throws Exception {
        ContextSnapshot snapshot = ContextSnapshot.captureAll();
        AtomicReference<String> inTask = new AtomicReference<>();
        AtomicReference<String> afterScope = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);

        workers.submit(() -> {
            try (ContextSnapshot.Scope scope = snapshot.setThreadLocals()) {
                inTask.set(DynamicDataSourceContextHolder.peek());
            }
            afterScope.set(DynamicDataSourceContextHolder.peek());
            done.countDown();
        });
        assertTrue(done.await(5, TimeUnit.SECONDS));
        assertNull(inTask.get(), "空栈快照恢复后 peek 为 null，路由主库不误路由");
        assertNull(afterScope.get());
    }

    @Test
    void nestedStackSnapshotShouldPreserveOrder() throws Exception {
        DsTestDb.insertSource(mainJdbc, "h2_ro", "只读库", 1, 1);
        DsTestDb.insertSource(mainJdbc, "h2_rw", "读写库", 0, 1);
        ContextSnapshot snapshot = dsApi.use("h2_ro", () -> dsApi.<ContextSnapshot>use("h2_rw", () -> ContextSnapshot.captureAll()));
        AtomicReference<String> firstPop = new AtomicReference<>();
        AtomicReference<String> secondPop = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);

        workers.submit(() -> {
            try (ContextSnapshot.Scope scope = snapshot.setThreadLocals()) {
                firstPop.set(DynamicDataSourceContextHolder.peek());
                DynamicDataSourceContextHolder.poll();
                secondPop.set(DynamicDataSourceContextHolder.peek());
            }
            done.countDown();
        });
        assertTrue(done.await(5, TimeUnit.SECONDS));
        assertEquals("h2_rw", firstPop.get(), "内层编码先弹出（后进先出）");
        assertEquals("h2_ro", secondPop.get(), "外层编码后弹出，栈序与原线程一致");
    }

    @Test
    void registerShouldReplaceSameKeyAndUnregisterSkipForeignAccessor() {
        ContextRegistry registry = ContextRegistry.getInstance();
        DsContextAccessor replaced = new DsContextAccessor();
        DsContextAccessor later = new DsContextAccessor();
        ThreadLocalAccessor<String> foreign = new ThreadLocalAccessor<>() {
            @Override
            public Object key() {
                return DsConstants.CONTEXT_PROPAGATION_KEY;
            }

            @Override
            public String getValue() {
                return null;
            }

            @Override
            public void setValue(String value) {
            }

            @Override
            public void reset() {
            }
        };
        try {
            replaced.register();
            later.register();
            assertSame(later, accessorOf(registry), "同 key 重复注册由 ContextRegistry 替换，后注册者胜出");

            registry.registerThreadLocalAccessor(foreign);
            later.unregister();
            accessor.unregister();
            assertSame(foreign, accessorOf(registry), "同 key 已被顶替时 unregister 跳过，不误删他人注册");
        } finally {
            registry.removeThreadLocalAccessor(DsConstants.CONTEXT_PROPAGATION_KEY);
            accessor.register();
        }
        assertSame(accessor, accessorOf(registry), "测试结束后恢复上下文 bean 的注册");
    }

    private static ThreadLocalAccessor<?> accessorOf(ContextRegistry registry) {
        return registry.getThreadLocalAccessors().stream()
            .filter(entry -> DsConstants.CONTEXT_PROPAGATION_KEY.equals(entry.key()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("sh.datasource accessor 未注册"));
    }

}
