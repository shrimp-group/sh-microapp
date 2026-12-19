package com.wkclz.micro.ds.client.service;

import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.creator.DefaultDataSourceCreator;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.bean.enums.DsReadonlyEnum;
import com.wkclz.micro.ds.client.config.DsClientConfig;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Description: 池注册表（内存表）：按编码懒建池、引用计数、失效重建、空闲回收
 * @author wangkaicun
 */
@Slf4j
@Component
public class DsPoolManager {

    private static final String EVICT_THREAD_NAME = "ds-evict";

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

    private volatile ScheduledExecutorService evictor;

    /**
     * 取得池引用：条目存在且未失效则引用 +1；已失效则销毁旧池后重建；不存在则建池，引用置 1。建池失败抛异常且不留条目
     */
    public DsPoolEntry acquire(String dsCode) {
        return locked(dsCode, () -> {
            DsPoolEntry entry = pools.get(dsCode);
            if (entry != null && !entry.isStale()) {
                entry.setRefCount(entry.getRefCount() + 1);
                entry.setLastAccessTime(System.currentTimeMillis());
                return entry;
            }
            if (entry != null) {
                destroy(dsCode, entry);
            }
            return create(dsCode);
        });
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

    @PostConstruct
    void startEvictor() {
        if (dsClientConfig.getIdleSeconds() <= 0) {
            log.info("ds evict disabled");
            return;
        }
        evictor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, EVICT_THREAD_NAME);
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
            log.error("ds pool create failed, code: {}", dsCode);
            throw e;
        }
        routingDataSource.addDataSource(dsCode, dataSource);
        DsPoolEntry entry = new DsPoolEntry(dsCode, dataSource, DsReadonlyEnum.READONLY.getCode().equals(ds.getReadonly()));
        pools.put(dsCode, entry);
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

}
