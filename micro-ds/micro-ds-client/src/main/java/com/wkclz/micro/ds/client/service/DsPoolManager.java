package com.wkclz.micro.ds.client.service;

import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.creator.DefaultDataSourceCreator;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.bean.constant.DsConstants;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.bean.enums.DsReadonlyEnum;
import com.wkclz.micro.ds.client.config.DsClientConfig;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * Description: 池注册表（内存表）：按编码懒建池、引用计数、失效重建、空闲回收、失败冷却、容量上限
 * @author wangkaicun
 */
@Slf4j
@Component
public class DsPoolManager {

    @Resource
    private DsSourceLoader sourceLoader;
    @Resource
    private DsClientConfig dsClientConfig;
    @Resource
    private DefaultDataSourceCreator dataSourceCreator;
    @Resource
    private DynamicRoutingDataSource routingDataSource;

    private final Map<String, DsPoolEntry> pools = new ConcurrentHashMap<>();

    private final Map<String, Object> locks = new ConcurrentHashMap<>();

    /**
     * 进行中的建池任务（编码 → future），同编码并发首访共享同一次建池
     */
    private final Map<String, CompletableFuture<DsPoolEntry>> pendingCreates = new ConcurrentHashMap<>();

    /**
     * 建池失败冷却记录（编码 → 失败时刻毫秒），剩余时长动态计算，成功建池即清除
     */
    private final Map<String, Long> createFailures = new ConcurrentHashMap<>();

    private volatile ScheduledExecutorService evictor;

    private volatile ExecutorService creator;

    /**
     * 取得池引用：条目存在且未失效则引用 +1；已失效销毁旧池；不存在则查库建池并限时等待。
     * 建池任务在专用线程池异步执行，引用在取得已注册条目后计入，等待超时/中断退出的线程不产生引用
     */
    public DsPoolEntry acquire(String dsCode) {
        checkCooldown(dsCode);
        return locked(dsCode, () -> {
            DsPoolEntry entry = reusableEntry(dsCode);
            return entry != null ? entry : createEntry(dsCode);
        });
    }

    /**
     * 可复用条目：存在且未失效则引用 +1；已失效销毁旧池，下次按最新信息重建
     */
    private DsPoolEntry reusableEntry(String dsCode) {
        DsPoolEntry entry = pools.get(dsCode);
        if (entry == null) {
            return null;
        }
        if (entry.isStale()) {
            destroy(dsCode, entry);
            return null;
        }
        entry.setRefCount(entry.getRefCount() + 1);
        entry.setLastAccessTime(System.currentTimeMillis());
        return entry;
    }

    /**
     * 建池路径：复用进行中的建池任务，无则容量检查后提交并限时等待
     */
    private DsPoolEntry createEntry(String dsCode) {
        CompletableFuture<DsPoolEntry> future = pendingCreates.get(dsCode);
        if (future == null) {
            evictLruIfOverCapacity();
            future = submitCreate(dsCode);
        }
        return awaitCreate(dsCode, future);
    }

    /**
     * 释放池引用：引用 -1；条目已失效且引用归零则销毁。条目已被其他线程重建时本次释放不再计入
     */
    public void release(DsPoolEntry entry) {
        locked(entry.getDsCode(), () -> {
            if (pools.get(entry.getDsCode()) != entry) {
                log.info("ds pool release skipped, entry replaced, code: {}", entry.getDsCode());
                return null;
            }
            entry.setRefCount(entry.getRefCount() - 1);
            entry.setLastAccessTime(System.currentTimeMillis());
            if (entry.isStale() && entry.getRefCount() == 0) {
                destroy(entry.getDsCode(), entry);
            }
            return null;
        });
    }

    /**
     * 数据源信息变更后调用：标记失效；引用归零立即销毁，否则等待 release 销毁，下次使用按最新信息重建
     */
    public void refresh(String dsCode) {
        log.info("ds pool refresh, code: {}", dsCode);
        locked(dsCode, () -> {
            DsPoolEntry entry = pools.get(dsCode);
            if (entry == null) {
                return null;
            }
            entry.setStale(true);
            if (entry.getRefCount() == 0) {
                destroy(dsCode, entry);
            }
            return null;
        });
    }

    public boolean pooled(String dsCode) {
        return pools.containsKey(dsCode);
    }

    /**
     * 路由 key 对应的池是否只读；主库与未建池的 key 均返回 false
     */
    public boolean isReadonly(String dsCode) {
        DsPoolEntry entry = pools.get(dsCode);
        return entry != null && entry.isReadonly();
    }

    /**
     * 空闲回收：引用为 0 且空闲超过 micro-ds.idle-seconds 的条目销毁（主库不在注册表内，不参与回收）
     */
    void evictIdle() {
        long deadline = System.currentTimeMillis() - dsClientConfig.getIdleSeconds() * 1000L;
        for (String dsCode : pools.keySet()) {
            locked(dsCode, () -> {
                DsPoolEntry entry = pools.get(dsCode);
                if (entry != null && entry.getRefCount() == 0 && entry.getLastAccessTime() <= deadline) {
                    destroy(dsCode, entry);
                }
                return null;
            });
        }
    }

    /**
     * 建池失败冷却检查：冷却期内快速抛异常，不查库不建池
     */
    private void checkCooldown(String dsCode) {
        Long failedAt = createFailures.get(dsCode);
        if (failedAt == null) {
            return;
        }
        long remainMillis = dsClientConfig.getFailureCooldownSeconds() * 1000L - (System.currentTimeMillis() - failedAt);
        if (remainMillis <= 0) {
            return;
        }
        long remainSeconds = (remainMillis + 999) / 1000;
        log.error("ds acquire rejected in create cooldown, code: {}, remainSeconds: {}", dsCode, remainSeconds);
        throw ValidationException.of("数据源[{}]建池失败冷却中，剩余{}s", dsCode, remainSeconds);
    }

    /**
     * 记录建池失败冷却起点；failure-cooldown-seconds=0 关闭熔断不记录
     */
    private void recordCooldown(String dsCode) {
        int cooldownSeconds = dsClientConfig.getFailureCooldownSeconds();
        if (cooldownSeconds <= 0) {
            return;
        }
        createFailures.put(dsCode, System.currentTimeMillis());
        log.info("ds create cooldown recorded, code: {}, cooldownSeconds: {}", dsCode, cooldownSeconds);
    }

    /**
     * 提交建池前容量检查：达到 max-active-data-sources 上限时淘汰无引用且最久未访问的动态池；
     * 全部在途时抛异常。0 表示无上限
     */
    private void evictLruIfOverCapacity() {
        int max = dsClientConfig.getMaxActiveDataSources();
        if (max <= 0 || pools.size() + pendingCreates.size() < max) {
            return;
        }
        // 候选扫描为无锁启发式读取，淘汰前在受害条目自身锁内复核
        DsPoolEntry victim = pools.values().stream()
            .filter(entry -> entry.getRefCount() == 0)
            .min(Comparator.comparingLong(DsPoolEntry::getLastAccessTime))
            .orElse(null);
        if (victim == null) {
            log.error("ds pool capacity exhausted, max: {}", max);
            throw ValidationException.of("动态数据源数量已达上限({})且无空闲可淘汰", max);
        }
        locked(victim.getDsCode(), () -> {
            DsPoolEntry current = pools.get(victim.getDsCode());
            if (current == victim && current.getRefCount() == 0) {
                destroy(victim.getDsCode(), current);
                log.info("ds pool evicted by lru, code: {}, max: {}", victim.getDsCode(), max);
            }
            return null;
        });
    }

    /**
     * 提交异步建池任务（专用 daemon 线程池），请求线程经 awaitCreate 限时等待
     */
    private CompletableFuture<DsPoolEntry> submitCreate(String dsCode) {
        CompletableFuture<DsPoolEntry> future = new CompletableFuture<>();
        pendingCreates.put(dsCode, future);
        future.whenComplete((result, error) -> pendingCreates.remove(dsCode));
        log.info("ds create task submitted, code: {}", dsCode);
        creator.execute(() -> runCreate(dsCode, future));
        return future;
    }

    /**
     * 建池任务：注册条目（引用 0，等待方取得结果后计入引用），失败透传异常；超时退出的等待方不取消任务
     */
    private void runCreate(String dsCode, CompletableFuture<DsPoolEntry> future) {
        try {
            future.complete(create(dsCode));
        } catch (RuntimeException e) {
            log.error("ds create task failed, code: {}", dsCode);
            future.completeExceptionally(e);
        }
    }

    /**
     * 限时等待建池结果：超时抛异常但任务继续，完成后后续访问复用结果
     */
    private DsPoolEntry awaitCreate(String dsCode, CompletableFuture<DsPoolEntry> future) {
        Integer timeoutSeconds = dsClientConfig.getCreateWaitTimeout();
        try {
            DsPoolEntry entry = timeoutSeconds != null && timeoutSeconds > 0
                ? future.get(timeoutSeconds, TimeUnit.SECONDS)
                : future.get();
            entry.setRefCount(entry.getRefCount() + 1);
            entry.setLastAccessTime(System.currentTimeMillis());
            return entry;
        } catch (TimeoutException e) {
            log.error("ds create wait timeout, code: {}", dsCode);
            throw ValidationException.of("数据源[{}]建池超时(>{}s)，请稍后重试", dsCode, timeoutSeconds);
        } catch (ExecutionException e) {
            throw (RuntimeException) e.getCause();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ValidationException.of("数据源[{}]建池等待被中断", dsCode);
        }
    }

    private DsPoolEntry create(String dsCode) {
        if (routingDataSource.getDataSources().containsKey(dsCode)) {
            log.error("ds pool create failed, code conflicts with primary: {}", dsCode);
            throw ValidationException.of("数据源编码[{}]与主库编码冲突", dsCode);
        }
        DsSource ds = sourceLoader.load(dsCode);
        DataSource dataSource;
        try {
            dataSource = dataSourceCreator.createDataSource(sourceLoader.toProperty(ds));
        } catch (RuntimeException e) {
            // 仅建池阶段失败进入冷却：编码缺失等校验失败不冷却，避免新建编码立即使用被误伤
            log.error("ds pool create failed, code: {}", dsCode);
            recordCooldown(dsCode);
            throw e;
        }
        routingDataSource.addDataSource(dsCode, dataSource);
        DsPoolEntry entry = new DsPoolEntry(dsCode, dataSource, DsReadonlyEnum.READONLY.getCode().equals(ds.getReadonly()));
        pools.put(dsCode, entry);
        createFailures.remove(dsCode);
        log.info("ds pool created, code: {}, readonly: {}", dsCode, entry.isReadonly());
        return entry;
    }

    /**
     * 仅在已复核为当前锁对象且条目刚被移除的临界区内调用，因此锁对象随条目一并清理
     */
    private void destroy(String dsCode, DsPoolEntry entry) {
        pools.remove(dsCode);
        locks.remove(dsCode);
        routingDataSource.removeDataSource(dsCode);
        log.info("ds pool destroyed, code: {}", dsCode);
    }

    /**
     * 按编码的锁：条目操作均在锁内完成，锁对象随条目销毁清理
     */
    private <T> T locked(String dsCode, Supplier<T> action) {
        while (true) {
            Object lock = resolveLock(dsCode);
            synchronized (lock) {
                // 取锁与进入 monitor 之间，锁对象可能已被销毁流程移除并替换：复核不相等则按当前锁对象重试
                if (locks.get(dsCode) != lock) {
                    continue;
                }
                return action.get();
            }
        }
    }

    /**
     * 解析编码对应的锁对象；独立成方法以便测试模拟"已取到锁但延迟进入 monitor"的窗口
     */
    Object resolveLock(String dsCode) {
        return locks.computeIfAbsent(dsCode, key -> new Object());
    }

    @PostConstruct
    void startEvictor() {
        if (dsClientConfig.getIdleSeconds() <= 0) {
            log.info("ds evict disabled");
            return;
        }
        evictor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, DsConstants.EVICT_THREAD_NAME);
            thread.setDaemon(true);
            return thread;
        });
        evictor.scheduleWithFixedDelay(this::evictIdle, dsClientConfig.getEvictIntervalSeconds(),
            dsClientConfig.getEvictIntervalSeconds(), TimeUnit.SECONDS);
        log.info("ds evict started, idleSeconds: {}, evictIntervalSeconds: {}",
            dsClientConfig.getIdleSeconds(), dsClientConfig.getEvictIntervalSeconds());
    }

    @PreDestroy
    void stopEvictor() {
        if (evictor != null) {
            evictor.shutdownNow();
            log.info("ds evict stopped");
        }
    }

    /**
     * 建池专用线程池：固定 daemon 池，建池慢/坏库不阻塞业务线程
     */
    @PostConstruct
    void startCreator() {
        AtomicInteger threadNumber = new AtomicInteger();
        creator = Executors.newFixedThreadPool(DsConstants.CREATE_POOL_THREADS, runnable -> {
            Thread thread = new Thread(runnable, DsConstants.CREATE_THREAD_NAME_PREFIX + threadNumber.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
        log.info("ds create executor started, threads: {}", DsConstants.CREATE_POOL_THREADS);
    }

    @PreDestroy
    void stopCreator() {
        if (creator != null) {
            creator.shutdownNow();
            log.info("ds create executor stopped");
        }
    }

}
