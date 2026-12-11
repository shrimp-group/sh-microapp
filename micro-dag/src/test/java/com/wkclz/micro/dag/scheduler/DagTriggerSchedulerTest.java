package com.wkclz.micro.dag.scheduler;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.dag.bean.dto.DagDefModel;
import com.wkclz.micro.dag.bean.dto.NodeDef;
import com.wkclz.micro.dag.bean.entity.DagProcessVersion;
import com.wkclz.micro.dag.bean.enums.NodeType;
import com.wkclz.micro.dag.bean.req.LaunchReq;
import com.wkclz.micro.dag.config.DagProperties;
import com.wkclz.micro.dag.service.DagInstanceService;
import com.wkclz.micro.dag.service.DagProcessVersionService;
import com.wkclz.redis.helper.RedisLock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 时间驱动触发器单测（事件驱动精确调度）：内存状态注册/重建/占位、one-shot 触发与槽位推进、
 * 发布刷新、兜底校对（版本差异 + 任务丢失重排）、集群锁幂等
 */
class DagTriggerSchedulerTest {

    private static final DateTimeFormatter FIRE_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private DagProcessVersionService versionService;
    private DagInstanceService dagInstanceService;
    private DagProperties properties;
    private RedisLock redisLock;
    private ObjectProvider<RedisLock> redisLockProvider;
    private ScheduledExecutorService executor;
    private ScheduledFuture<?> scheduledFuture;
    private DagTriggerScheduler scheduler;

    @BeforeEach
    void setUp() {
        versionService = mock(DagProcessVersionService.class);
        dagInstanceService = mock(DagInstanceService.class);
        properties = new DagProperties();
        redisLock = mock(RedisLock.class);
        when(redisLock.tryLock(anyString(), anyLong(), any())).thenReturn("req-1");
        redisLockProvider = (ObjectProvider<RedisLock>) mock(ObjectProvider.class);
        when(redisLockProvider.getIfAvailable()).thenReturn(redisLock);
        executor = mock(ScheduledExecutorService.class);
        scheduledFuture = mock(ScheduledFuture.class);
        // schedule 返回 ScheduledFuture<?> 通配符捕获，thenReturn 泛型不匹配，须用 doReturn
        doReturn(scheduledFuture).when(executor).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
        scheduler = buildScheduler();
    }

    /** @Resource 字段注入的手工装配，executor 用 mock，任务体由测试捕获后手动执行 */
    private DagTriggerScheduler buildScheduler() {
        DagTriggerScheduler scheduler = new DagTriggerScheduler();
        ReflectionTestUtils.setField(scheduler, "versionService", versionService);
        ReflectionTestUtils.setField(scheduler, "dagInstanceService", dagInstanceService);
        ReflectionTestUtils.setField(scheduler, "properties", properties);
        ReflectionTestUtils.setField(scheduler, "redisLockProvider", redisLockProvider);
        ReflectionTestUtils.setField(scheduler, "executor", executor);
        return scheduler;
    }

    @SuppressWarnings("unchecked")
    private Map<String, DagTriggerScheduler.TriggerState> states() {
        return (Map<String, DagTriggerScheduler.TriggerState>) ReflectionTestUtils.getField(scheduler, "states");
    }

    // ---------- init ----------

    @Test
    void init_enabled_rebuildsAllWithRealExecutor() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 0 * * * *"));

        scheduler.init();

        // 真实 executor 覆盖 mock：调度任务提交即创建线程（覆盖 daemon 线程工厂）
        assertTrue(ReflectionTestUtils.getField(scheduler, "executor") != executor);
        assertEquals(1, states().size());
        assertEquals(1, states().get("d1").getDagVersion());
    }

    @Test
    void init_disabled_noRebuild() {
        properties.getTrigger().setEnabled(false);

        scheduler.init();

        verify(versionService, never()).selectByEntity(any());
        assertTrue(states().isEmpty());
    }

    // ---------- refresh：单流程重建 / 全量重建 / 占位 / 容错 ----------

    @Test
    void refresh_publicDisabled_skips() {
        properties.getTrigger().setEnabled(false);

        scheduler.refresh("d1");

        verify(versionService, never()).selectByEntity(any());
        assertTrue(states().isEmpty());
    }

    @Test
    void refresh_blankDagCode_fullRebuild() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 0 * * * *"));
        scheduler.refresh("d1", LocalDateTime.now().withNano(0));

        // 全量重建：先清空既有状态（取消旧调度）再重载
        scheduler.refresh("");

        assertEquals(1, states().size());
        verify(scheduledFuture).cancel(false);
        verify(executor, times(2)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void refresh_timerRegistersSchedule() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 0 * * * *"));

        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);

        DagTriggerScheduler.TriggerState state = states().get("d1");
        assertEquals(1, state.getDagVersion());
        // 整点 cron：下一次触发点为下一个整小时
        assertTrue(state.getNextFire().isAfter(t0));
        assertEquals(0, state.getNextFire().getMinute());
        assertEquals(0, state.getNextFire().getSecond());
        assertEquals(Map.of("bizKey", "v1"), state.getTriggerParams());
        ArgumentCaptor<Runnable> cap = ArgumentCaptor.forClass(Runnable.class);
        verify(executor).schedule(cap.capture(), anyLong(), any(TimeUnit.class));
        assertNotNull(cap.getValue());
    }

    @Test
    void refresh_timerWithoutTriggerParams_emptyMap() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(defWithStart(Map.of("triggerType", "TIMER", "cron", "0 0 * * * *")));

        scheduler.refresh("d1", LocalDateTime.now().withNano(0));

        assertEquals(Map.of(), states().get("d1").getTriggerParams());
    }

    @Test
    void refresh_timerWithoutCron_placeholder() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(defWithStart(Map.of("triggerType", "TIMER")));

        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);

        DagTriggerScheduler.TriggerState state = states().get("d1");
        assertEquals(1, state.getDagVersion());
        // 占位状态：cron/nextFire 为空，不注册调度
        assertNull(state.getCron());
        assertNull(state.getNextFire());
        verify(executor, never()).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void refresh_illegalCron_placeholder() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "not a cron"));

        scheduler.refresh("d1", LocalDateTime.now().withNano(0));

        DagTriggerScheduler.TriggerState state = states().get("d1");
        assertNull(state.getCron());
        verify(executor, never()).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void refresh_noTimerTrigger_placeholder() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(defWithStart(Map.of("foo", "bar")));

        scheduler.refresh("d1", LocalDateTime.now().withNano(0));

        assertNull(states().get("d1").getCron());
        verify(executor, never()).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void refresh_loadThrows_noState() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenThrow(new RuntimeException("db down"));

        scheduler.refresh("d1", LocalDateTime.now().withNano(0));

        assertTrue(states().isEmpty());
        verify(executor, never()).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void refresh_noPublishedVersion_removesState() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 0 * * * *"));
        scheduler.refresh("d1", LocalDateTime.now().withNano(0));
        // 定义已无 PUBLISHED 版本：取消调度并移除状态
        when(versionService.selectByEntity(any())).thenReturn(List.of());

        scheduler.refresh("d1");

        assertTrue(states().isEmpty());
        verify(scheduledFuture).cancel(false);
    }

    @Test
    void refresh_rebuildCancelsOldFuture() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 0 * * * *"));
        scheduler.refresh("d1", LocalDateTime.now().withNano(0));

        // 版本变更重建：旧任务取消，新任务注册
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 30 * * * *"));
        scheduler.refresh("d1", LocalDateTime.now().withNano(0));

        verify(scheduledFuture).cancel(false);
        // 新 cron（每小时 30 分）：下一槽位在 30 分
        assertEquals(30, states().get("d1").getNextFire().getMinute());
        verify(executor, times(2)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    // ---------- fireAndReschedule：触发、推进、幂等、容错 ----------

    /** refresh 后捕获触发任务体 */
    private Runnable capturedTask() {
        ArgumentCaptor<Runnable> cap = ArgumentCaptor.forClass(Runnable.class);
        verify(executor, times(1)).schedule(cap.capture(), anyLong(), any(TimeUnit.class));
        return cap.getValue();
    }

    @Test
    void fireAndReschedule_launchesWithTraceCodeAndAdvances() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));
        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        Runnable task = capturedTask();
        // 每秒 cron：触发槽位为 t0+1s
        LocalDateTime slot = t0.plusSeconds(1);

        task.run();

        // traceCode 含槽位时间，launch 携带触发参数
        ArgumentCaptor<LaunchReq> reqCap = ArgumentCaptor.forClass(LaunchReq.class);
        verify(dagInstanceService).launch(reqCap.capture());
        assertEquals("d1", reqCap.getValue().getDagCode());
        assertEquals("TIMER-d1-v1-" + slot.format(FIRE_TIME), reqCap.getValue().getTraceCode());
        assertEquals(Map.of("bizKey", "v1"), reqCap.getValue().getParams());
        verify(redisLock).releaseLock("dag:trigger:lock:d1:" + slot.format(FIRE_TIME), "req-1");
        // 触发后以原槽位时间推进下一槽位并续排
        assertEquals(slot.plusSeconds(1), states().get("d1").getNextFire());
        verify(executor, times(2)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fireAndReschedule_stateReplaced_discarded() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));
        scheduler.refresh("d1", LocalDateTime.now().withNano(0));
        Runnable task = capturedTask();
        // 状态已被重建：过期触发丢弃
        states().put("d1", new DagTriggerScheduler.TriggerState());

        task.run();

        verify(dagInstanceService, never()).launch(any());
        verify(executor, times(1)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fireAndReschedule_lockMissing_warnsAndAdvances() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));
        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        Runnable task = capturedTask();
        when(redisLockProvider.getIfAvailable()).thenReturn(null);

        task.run();

        verify(dagInstanceService, never()).launch(any());
        assertEquals(t0.plusSeconds(2), states().get("d1").getNextFire());
        verify(executor, times(2)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fireAndReschedule_lockNotAcquired_skipsLaunchAndAdvances() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));
        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        Runnable task = capturedTask();
        when(redisLock.tryLock(anyString(), anyLong(), any())).thenReturn(null);

        task.run();

        verify(dagInstanceService, never()).launch(any());
        assertEquals(t0.plusSeconds(2), states().get("d1").getNextFire());
        verify(executor, times(2)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fireAndReschedule_idempotentSkip_advances() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));
        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        Runnable task = capturedTask();
        when(dagInstanceService.launch(any()))
            .thenThrow(new ValidationException("traceCode 已存在: TIMER-d1-v1-" + t0.format(FIRE_TIME)));

        task.run();

        assertEquals(t0.plusSeconds(2), states().get("d1").getNextFire());
        verify(executor, times(2)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fireAndReschedule_otherValidationException_loggedAndAdvances() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));
        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        Runnable task = capturedTask();
        when(dagInstanceService.launch(any())).thenThrow(new ValidationException("无可用的 PUBLISHED 定义"));

        task.run();

        assertEquals(t0.plusSeconds(2), states().get("d1").getNextFire());
        verify(executor, times(2)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fireAndReschedule_launchThrows_caughtAndAdvances() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));
        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        Runnable task = capturedTask();
        when(dagInstanceService.launch(any())).thenThrow(new RuntimeException("db down"));

        task.run();

        assertEquals(t0.plusSeconds(2), states().get("d1").getNextFire());
        verify(executor, times(2)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fireAndReschedule_tryLockThrows_caughtAndAdvances() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));
        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        Runnable task = capturedTask();
        when(redisLock.tryLock(anyString(), anyLong(), any())).thenThrow(new RuntimeException("redis down"));

        task.run();

        verify(dagInstanceService, never()).launch(any());
        assertEquals(t0.plusSeconds(2), states().get("d1").getNextFire());
        verify(executor, times(2)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fireAndReschedule_stateReplacedDuringFire_advanceSkipped() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));
        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        Runnable task = capturedTask();
        // 触发执行期间状态被重建（tryLock 内嵌模拟）：不再续期
        doAnswer(inv -> {
            states().put("d1", new DagTriggerScheduler.TriggerState());
            return "req-1";
        }).when(redisLock).tryLock(anyString(), anyLong(), any());

        task.run();

        verify(executor, times(1)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    // ---------- fallback：兜底校对 ----------

    @Test
    void fallback_disabled_skips() {
        properties.getTrigger().setEnabled(false);

        scheduler.fallback();

        verify(versionService, never()).selectByEntity(any());
    }

    @Test
    void fallback_intervalZero_skips() {
        properties.getTrigger().setFallbackIntervalMs(0);

        scheduler.fallback();

        verify(versionService, never()).selectByEntity(any());
    }

    @Test
    void fallback_versionChanged_rebuilds() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 0 * * * *"));
        scheduler.refresh("d1", LocalDateTime.now().withNano(0));
        // 版本升级到 v2（cron 变化）→ 差异重建
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 2)));
        when(versionService.load("d1", 2)).thenReturn(timerDef("d1", 2, "0 30 * * * *"));

        scheduler.fallback();

        assertEquals(2, states().get("d1").getDagVersion());
    }

    @Test
    void fallback_newDag_refreshes() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 0 * * * *"));
        scheduler.refresh("d1", LocalDateTime.now().withNano(0));
        // 新增 d2 → 差异重建
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1), meta("d2", 1)));
        when(versionService.load("d2", 1)).thenReturn(timerDef("d2", 1, "0 0 * * * *"));

        scheduler.fallback();

        assertEquals(2, states().size());
    }

    @Test
    void fallback_removedDag_refreshes() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 0 * * * *"));
        scheduler.refresh("d1", LocalDateTime.now().withNano(0));
        // 定义消失（无 PUBLISHED 版本）→ 移除状态
        when(versionService.selectByEntity(any())).thenReturn(List.of());

        scheduler.fallback();

        assertTrue(states().isEmpty());
    }

    @Test
    void fallback_unchanged_noRebuild() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 0 * * * *"));

        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        scheduler.fallback();

        // 版本一致不重建：load 与调度各仅一次
        verify(versionService, times(1)).load(anyString(), any());
        verify(executor, times(1)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fallback_taskLost_nextFireDue_reschedules() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));

        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        DagTriggerScheduler.TriggerState state = states().get("d1");
        state.setFuture(null);
        state.setNextFire(t0.minusSeconds(1));

        scheduler.fallback();

        // 任务缺失且 nextFire 已到 → 兜底重排
        verify(executor, times(2)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fallback_taskDone_nextFireDue_reschedules() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));

        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        DagTriggerScheduler.TriggerState state = states().get("d1");
        when(scheduledFuture.isDone()).thenReturn(true);
        state.setNextFire(t0.minusSeconds(1));

        scheduler.fallback();

        verify(executor, times(2)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fallback_taskAlive_nextFireDue_noReschedule() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "* * * * * *"));

        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        states().get("d1").setNextFire(t0.minusSeconds(1));

        scheduler.fallback();

        verify(executor, times(1)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fallback_taskDone_nextFireFuture_noReschedule() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 0 * * * *"));

        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        when(scheduledFuture.isDone()).thenReturn(true);

        scheduler.fallback();

        verify(executor, times(1)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fallback_placeholder_noReschedule() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(defWithStart(Map.of("foo", "bar")));

        scheduler.refresh("d1", LocalDateTime.now().withNano(0));
        scheduler.fallback();

        // 占位状态（cron 为空）不参与重排
        verify(executor, never()).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    @Test
    void fallback_nextFireNull_noReschedule() {
        when(versionService.selectByEntity(any())).thenReturn(List.of(meta("d1", 1)));
        when(versionService.load("d1", 1)).thenReturn(timerDef("d1", 1, "0 0 * * * *"));

        LocalDateTime t0 = LocalDateTime.now().withNano(0);
        scheduler.refresh("d1", t0);
        // cron 非空但槽位缺失（nextFire 为空）：占位判定第二条件，同样跳过重排
        states().get("d1").setNextFire(null);

        scheduler.fallback();

        // 仅 refresh 注册过一次调度，fallback 不追加
        verify(executor, times(1)).schedule(any(Runnable.class), anyLong(), any(TimeUnit.class));
    }

    // ---------- 测试数据 ----------

    private DagProcessVersion meta(String dagCode, int version) {
        DagProcessVersion d = new DagProcessVersion();
        d.setDagCode(dagCode);
        d.setDagVersion(version);
        d.setStatus("PUBLISHED");
        return d;
    }

    private DagDefModel timerDef(String dagCode, int version, String cron) {
        NodeDef start = new NodeDef();
        start.setCode("start");
        start.setNodeType(NodeType.START.getCode());
        start.setParams(Map.of("triggerType", "TIMER", "cron", cron,
            "triggerParams", Map.of("bizKey", "v" + version)));
        DagDefModel def = new DagDefModel();
        def.setDagCode(dagCode);
        def.setDagVersion(version);
        def.setNodes(List.of(start));
        return def;
    }

    private DagDefModel defWithStart(Map<String, Object> params) {
        NodeDef start = new NodeDef();
        start.setCode("start");
        start.setNodeType(NodeType.START.getCode());
        start.setParams(params);
        DagDefModel def = new DagDefModel();
        def.setDagCode("d1");
        def.setDagVersion(1);
        def.setNodes(List.of(start));
        return def;
    }
}
