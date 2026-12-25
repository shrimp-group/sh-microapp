package com.wkclz.micro.dag.scheduler;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.dag.bean.constant.DagConstants;
import com.wkclz.micro.dag.bean.dto.DagDefModel;
import com.wkclz.micro.dag.bean.dto.NodeDef;
import com.wkclz.micro.dag.bean.entity.DagProcessVersion;
import com.wkclz.micro.dag.bean.enums.ProcessStatus;
import com.wkclz.micro.dag.bean.enums.NodeType;
import com.wkclz.micro.dag.bean.req.LaunchReq;
import com.wkclz.micro.dag.config.DagProperties;
import com.wkclz.micro.dag.service.DagProcessVersionService;
import com.wkclz.micro.dag.service.DagInstanceService;
import com.wkclz.redis.helper.RedisLock;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * START 节点时间驱动触发器（事件驱动精确调度）：
 * 启动全量加载 PUBLISHED 定义，内存持有 cron 触发状态（dagCode → TriggerState），
 * 单线程 executor 按槽位 nextFire 精确调度 one-shot 触发任务，到点 launch 实例
 * （traceCode 以槽位时间做幂等键，Redis 锁防集群竞争）；
 * 定义发布事件（TRIGGER_REFRESH 广播 → refresh）即时重建触发状态，fallback 低频校对兜底事件丢失；
 * 触发后以原槽位时间推进下一槽位，停机错过的历史槽位不补触发（从当前时间重新起算）
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "dag", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DagTriggerScheduler {

    private static final DateTimeFormatter FIRE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Resource
    private DagProperties properties;
    @Resource
    private DagInstanceService dagInstanceService;
    @Resource
    private DagProcessVersionService versionService;
    /** RedisLock 由 sh-redis @Component 装配，无 Redis 环境可能缺失，缺失时触发跳过不崩 */
    @Resource
    private ObjectProvider<RedisLock> redisLockProvider;

    /** 单线程调度执行器（daemon，实例内串行触发），init 时创建；dag.trigger.enabled=false 时不创建 */
    private ScheduledExecutorService executor;

    /** 内存触发状态：dagCode → 触发状态（refresh 重建，实例重启即失效） */
    private final Map<String, TriggerState> states = new HashMap<>();

    @PostConstruct
    public void init() {
        if (!properties.getTrigger().isEnabled()) {
            log.info("micro-dag: dag.trigger.enabled=false，时间驱动触发器未启用");
            return;
        }
        log.info("micro-dag: 初始化时间驱动触发器（事件驱动精确调度） fallbackIntervalMs={}",
            properties.getTrigger().getFallbackIntervalMs());
        this.executor = Executors.newSingleThreadScheduledExecutor(namedFactory("dag-trigger"));
        refresh(null, LocalDateTime.now());
    }

    /** 低频兜底校对：事件丢失时的版本差异对账 + 调度任务丢失重排（fallbackIntervalMs<=0 禁用） */
    @Scheduled(fixedDelayString = "${dag.trigger.fallback-interval-ms:300000}")
    public void fallback() {
        if (!properties.getTrigger().isEnabled()) {
            log.info("micro-dag: dag.trigger.enabled=false，兜底校对跳过");
            return;
        }
        if (properties.getTrigger().getFallbackIntervalMs() <= 0) {
            return;
        }
        diffAndRefresh(LocalDateTime.now());
    }

    /** 触发器刷新入口（发布事件监听调用）：dagCode 空为全量重建 */
    public synchronized void refresh(String dagCode) {
        if (!properties.getTrigger().isEnabled()) {
            log.info("micro-dag: dag.trigger.enabled=false，触发器刷新跳过 dagCode={}", dagCode);
            return;
        }
        refresh(dagCode, LocalDateTime.now());
    }

    /** 重建触发状态（包级可见便于测试注入 now）：dagCode 空为全量重建（等同 init），否则取该 dagCode 最大 PUBLISHED 版本重建 */
    synchronized void refresh(String dagCode, LocalDateTime now) {
        if (dagCode == null || dagCode.isBlank()) {
            rebuildAll(now);
            return;
        }
        Integer dagVersion = publishedMaxVersionOf(dagCode);
        if (dagVersion == null) {
            // 定义已无 PUBLISHED 版本：取消调度并移除状态
            if (removeState(dagCode) != null) {
                log.info("micro-dag: 定义无 PUBLISHED 版本，触发状态移除 dagCode={}", dagCode);
            }
            return;
        }
        buildState(dagCode, dagVersion, now);
    }

    /** 全量重建：清空全部状态与调度后重载 PUBLISHED 定义（等同 init） */
    private void rebuildAll(LocalDateTime now) {
        for (String dagCode : new ArrayList<>(states.keySet())) {
            removeState(dagCode);
        }
        Map<String, Integer> versions = publishedMaxVersions();
        log.info("micro-dag: 触发器全量重建 dagCount={}", versions.size());
        for (Map.Entry<String, Integer> entry : versions.entrySet()) {
            buildState(entry.getKey(), entry.getValue(), now);
        }
    }

    /** 兜底校对：PUBLISHED 版本差异（变化/新增/消失）逐个 refresh + 调度任务丢失时按到期槽位重排 */
    synchronized void diffAndRefresh(LocalDateTime now) {
        Map<String, Integer> versions = publishedMaxVersions();
        for (Map.Entry<String, Integer> entry : versions.entrySet()) {
            TriggerState state = states.get(entry.getKey());
            if (state == null || !entry.getValue().equals(state.getDagVersion())) {
                refresh(entry.getKey(), now);
            }
        }
        for (String dagCode : new ArrayList<>(states.keySet())) {
            if (!versions.containsKey(dagCode)) {
                refresh(dagCode, now);
            }
        }
        for (Map.Entry<String, TriggerState> entry : states.entrySet()) {
            TriggerState state = entry.getValue();
            if (state.getCron() == null || state.getNextFire() == null) {
                continue;
            }
            ScheduledFuture<?> future = state.getFuture();
            if ((future == null || future.isDone()) && !state.getNextFire().isAfter(now)) {
                log.warn("micro-dag: 调度任务缺失，兜底重排 dagCode={} nextFire={}", entry.getKey(), state.getNextFire());
                schedule(entry.getKey(), state);
            }
        }
    }

    /** PUBLISHED 定义按 dagCode 取最大 dagVersion */
    private Map<String, Integer> publishedMaxVersions() {
        DagProcessVersion query = new DagProcessVersion();
        query.setStatus(ProcessStatus.PUBLISHED.name());
        List<DagProcessVersion> defs = versionService.selectByEntity(query);
        Map<String, Integer> versions = new HashMap<>();
        for (DagProcessVersion d : defs) {
            versions.merge(d.getDagCode(), d.getDagVersion() == null ? 0 : d.getDagVersion(), Math::max);
        }
        return versions;
    }

    /** 单 dagCode 的最大 PUBLISHED 版本，无发布版本返回 null */
    private Integer publishedMaxVersionOf(String dagCode) {
        DagProcessVersion query = new DagProcessVersion();
        query.setDagCode(dagCode);
        query.setStatus(ProcessStatus.PUBLISHED.name());
        List<DagProcessVersion> defs = versionService.selectByEntity(query);
        Integer max = null;
        for (DagProcessVersion d : defs) {
            int v = d.getDagVersion() == null ? 0 : d.getDagVersion();
            max = max == null || v > max ? v : max;
        }
        return max;
    }

    /** 取第一个 TIMER 触发的 START 节点重建状态：可解析 cron 注册调度；无可用 TIMER 触发写入占位状态（不调度，版本变更前不重复加载） */
    private void buildState(String dagCode, Integer dagVersion, LocalDateTime now) {
        removeState(dagCode);
        DagDefModel def;
        try {
            def = versionService.load(dagCode, dagVersion);
        } catch (Exception e) {
            log.error("micro-dag: 触发状态重建失败 dagCode={} dagVersion={}", dagCode, dagVersion, e);
            return;
        }
        for (NodeDef n : def.getNodes()) {
            if (!NodeType.START.getCode().equals(n.getNodeType()) || n.getParams() == null
                || !DagConstants.TRIGGER_TYPE_TIMER.equals(n.getParams().get("triggerType"))) {
                continue;
            }
            Object cronValue = n.getParams().get("cron");
            if (cronValue == null || cronValue.toString().isBlank()) {
                log.error("micro-dag: TIMER 触发缺少 cron dagCode={} dagVersion={} node={}", dagCode, dagVersion, n.getCode());
                continue;
            }
            try {
                CronExpression cron = CronExpression.parse(cronValue.toString());
                TriggerState state = new TriggerState();
                state.setDagVersion(dagVersion);
                state.setCron(cron);
                state.setNextFire(cron.next(now));
                state.setTriggerParams(triggerParamsOf(n));
                states.put(dagCode, state);
                schedule(dagCode, state);
                log.info("micro-dag: TIMER 触发注册 dagCode={} dagVersion={} node={} cron={} nextFire={}",
                    dagCode, dagVersion, n.getCode(), cronValue, state.getNextFire());
                return;
            } catch (IllegalArgumentException e) {
                log.error("micro-dag: cron 非法 dagCode={} dagVersion={} cron={}", dagCode, dagVersion, cronValue, e);
            }
        }
        TriggerState empty = new TriggerState();
        empty.setDagVersion(dagVersion);
        states.put(dagCode, empty);
        log.info("micro-dag: 定义无可用 TIMER 触发，占位不调度 dagCode={} dagVersion={}", dagCode, dagVersion);
    }

    /** START 节点 params 中的 triggerParams，缺失为空 Map */
    @SuppressWarnings("unchecked")
    private Map<String, Object> triggerParamsOf(NodeDef n) {
        Object triggerParams = n.getParams().get("triggerParams");
        return triggerParams instanceof Map ? (Map<String, Object>) triggerParams : Map.of();
    }

    /** 注册下一次 one-shot 触发任务：delay 为负或 0 立即执行 */
    private void schedule(String dagCode, TriggerState state) {
        long delayMs = Duration.between(LocalDateTime.now(), state.getNextFire()).toMillis();
        ScheduledFuture<?> future = executor.schedule(() -> fireAndReschedule(dagCode, state),
            Math.max(delayMs, 0), TimeUnit.MILLISECONDS);
        state.setFuture(future);
    }

    /** 到点触发并推进下一槽位：launch 成功/幂等跳过/锁竞争跳过/失败均推进；状态已被重建时过期触发丢弃 */
    void fireAndReschedule(String dagCode, TriggerState state) {
        synchronized (this) {
            if (states.get(dagCode) != state) {
                log.info("micro-dag: 触发状态已被重建，过期触发丢弃 dagCode={}", dagCode);
                return;
            }
        }
        LocalDateTime slot = state.getNextFire();
        try {
            RedisLock redisLock = redisLockProvider.getIfAvailable();
            if (redisLock == null) {
                log.warn("micro-dag: RedisLock 缺失，本次触发跳过 dagCode={} slot={}", dagCode, slot);
            } else {
                fire(dagCode, state, redisLock);
            }
        } catch (Exception e) {
            log.error("micro-dag: 定时触发异常 dagCode={} slot={}", dagCode, slot, e);
        } finally {
            advance(dagCode, state, slot);
        }
    }

    /** 以原槽位时间推进下一槽位并注册下一次触发任务；状态已被重建时不再推进（防过期任务续期） */
    private void advance(String dagCode, TriggerState state, LocalDateTime slot) {
        synchronized (this) {
            if (states.get(dagCode) != state) {
                return;
            }
            state.setNextFire(state.getCron().next(slot));
            schedule(dagCode, state);
        }
    }

    /** 取消 dagCode 已调度任务并移除状态，返回被移除的状态（无则 null） */
    private TriggerState removeState(String dagCode) {
        TriggerState old = states.remove(dagCode);
        if (old != null && old.getFuture() != null) {
            old.getFuture().cancel(false);
        }
        return old;
    }

    /** 触发一个槽位：traceCode 含槽位时间，launch 的 traceCode 唯一校验天然幂等；Redis 锁防集群竞争 */
    private void fire(String dagCode, TriggerState state, RedisLock redisLock) {
        String fireTimeKey = state.getNextFire().format(FIRE_TIME_FORMATTER);
        String traceCode = "TIMER-" + dagCode + "-v" + state.getDagVersion() + "-" + fireTimeKey;
        String lockKey = "dag:trigger:lock:" + dagCode + ":" + fireTimeKey;
        String requestId = redisLock.tryLock(lockKey, 15, TimeUnit.SECONDS);
        if (requestId == null) {
            log.info("micro-dag: 触发锁未获取，跳过 dagCode={} fireTime={}", dagCode, fireTimeKey);
            return;
        }
        try {
            LaunchReq req = new LaunchReq();
            req.setDagCode(dagCode);
            req.setTraceCode(traceCode);
            req.setParams(state.getTriggerParams());
            try {
                dagInstanceService.launch(req);
                log.info("micro-dag: 定时触发成功 dagCode={} traceCode={}", dagCode, traceCode);
            } catch (ValidationException e) {
                if (e.getMessage() != null && e.getMessage().contains("traceCode 已存在")) {
                    log.info("micro-dag: 定时触发幂等跳过 traceCode={}", traceCode);
                } else {
                    log.error("micro-dag: 定时触发失败 traceCode={}", traceCode, e);
                }
            }
        } finally {
            redisLock.releaseLock(lockKey, requestId);
        }
    }

    /** daemon 线程工厂（对齐 DagWorkerExecutor.namedFactory） */
    private static ThreadFactory namedFactory(String name) {
        return r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            return t;
        };
    }

    /** 单定义触发状态（内存态，实例重启即失效，refresh 重建） */
    @Data
    static class TriggerState {
        private Integer dagVersion;
        private CronExpression cron;
        private LocalDateTime nextFire;
        private Map<String, Object> triggerParams;
        /** 当前槽位的 one-shot 调度任务（占位状态为 null） */
        private ScheduledFuture<?> future;
    }
}
