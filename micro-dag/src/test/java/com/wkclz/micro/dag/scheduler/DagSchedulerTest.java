package com.wkclz.micro.dag.scheduler;

import com.wkclz.micro.dag.bean.dto.DagDefModel;
import com.wkclz.micro.dag.bean.dto.NodeDef;
import com.wkclz.micro.dag.bean.dto.NodeInstanceLeaseDto;
import com.wkclz.micro.dag.bean.entity.DagInstance;
import com.wkclz.micro.dag.bean.entity.DagNodeInstance;
import com.wkclz.micro.dag.bean.enums.ExecutionEvent;
import com.wkclz.micro.dag.bean.enums.NodeType;
import com.wkclz.micro.dag.bean.enums.SystemHandler;
import com.wkclz.micro.dag.config.DagProperties;
import com.wkclz.micro.dag.core.DagReadyCalculator;
import com.wkclz.micro.dag.mapper.DagInstanceMapper;
import com.wkclz.micro.dag.mapper.DagNodeInstanceMapper;
import com.wkclz.micro.dag.service.DagProcessVersionService;
import com.wkclz.micro.dag.service.DagEngineService;
import com.wkclz.micro.dag.service.DagExecutionLogService;
import com.wkclz.micro.dag.worker.DagWorkerExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DagSchedulerTest {

    private static final String INSTANCE_CODE = "INST20261114000001";

    private DagInstanceMapper instanceMapper;
    private DagNodeInstanceMapper nodeMapper;
    private DagProcessVersionService versionService;
    private DagExecutionLogService logService;
    private DagReadyCalculator readyCalculator;
    private DagWorkerExecutor worker;
    private DagEngineService engineService;
    private DagProperties properties;
    private DagScheduler scheduler;

    @BeforeEach
    void setUp() {
        instanceMapper = mock(DagInstanceMapper.class);
        nodeMapper = mock(DagNodeInstanceMapper.class);
        versionService = mock(DagProcessVersionService.class);
        logService = mock(DagExecutionLogService.class);
        readyCalculator = mock(DagReadyCalculator.class);
        worker = mock(DagWorkerExecutor.class);
        engineService = mock(DagEngineService.class);
        properties = new DagProperties();
        scheduler = new DagScheduler();
        ReflectionTestUtils.setField(scheduler, "instanceMapper", instanceMapper);
        ReflectionTestUtils.setField(scheduler, "nodeMapper", nodeMapper);
        ReflectionTestUtils.setField(scheduler, "versionService", versionService);
        ReflectionTestUtils.setField(scheduler, "logService", logService);
        ReflectionTestUtils.setField(scheduler, "readyCalculator", readyCalculator);
        ReflectionTestUtils.setField(scheduler, "worker", worker);
        ReflectionTestUtils.setField(scheduler, "engineService", engineService);
        ReflectionTestUtils.setField(scheduler, "properties", properties);
    }

    @Test
    void tick_pubsubChannel_skipsScan() {
        properties.setChannel("pubsub");

        scheduler.tick();

        verify(nodeMapper, never()).promoteRetrying(any());
    }

    @Test
    void tick_defaultChannel_scans() {
        when(instanceMapper.listRunning()).thenReturn(List.of());

        scheduler.tick();

        verify(nodeMapper).promoteRetrying(any());
    }

    @Test
    void wakeUp_dbChannel_ignored() {
        properties.setChannel("db");

        scheduler.wakeUp();

        verify(nodeMapper, never()).promoteRetrying(any());
    }

    @Test
    void wakeUp_autoChannel_scans() {
        when(instanceMapper.listRunning()).thenReturn(List.of());

        scheduler.wakeUp();

        verify(nodeMapper).promoteRetrying(any());
    }

    @Test
    void scan_claimsReadyNodeAndSubmits() {
        DagInstance instance = instance();
        DagNodeInstance node = node("A", null);
        when(instanceMapper.listRunning()).thenReturn(List.of(instance));
        when(nodeMapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(node));
        when(readyCalculator.readyNodes(any(), any(), any(), any())).thenReturn(Set.of("A"));
        when(nodeMapper.casClaim(any(NodeInstanceLeaseDto.class))).thenReturn(1);

        scheduler.scan();

        ArgumentCaptor<DagNodeInstance> captor = ArgumentCaptor.forClass(DagNodeInstance.class);
        verify(worker).submit(captor.capture(), eq(instance));
        DagNodeInstance submitted = captor.getValue();
        assertEquals("RUNNING", submitted.getStatus());
        assertEquals(1, submitted.getAttempt());
        assertNotNull(submitted.getLeaseOwner());
        assertNotNull(submitted.getLeaseExpireTime());
        verify(logService).log(eq(INSTANCE_CODE), eq("A"), eq(1), eq(ExecutionEvent.CLAIM), isNull(), anyString());
    }

    @Test
    void scan_specialNodeWithoutHandler_directSuccessWithoutWorker() {
        DagInstance instance = instance();
        DagNodeInstance node = node("A", null);
        node.setHandler(null);   // 存量兼容：START/END/BRANCH 未配置 handler 时保持直达成功
        when(instanceMapper.listRunning()).thenReturn(List.of(instance));
        when(nodeMapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(node));
        when(readyCalculator.readyNodes(any(), any(), any(), any())).thenReturn(Set.of("A"));
        when(nodeMapper.casClaim(any(NodeInstanceLeaseDto.class))).thenReturn(1);
        DagDefModel def = new DagDefModel();
        NodeDef startNode = new NodeDef();
        startNode.setCode("A");
        startNode.setNodeType(NodeType.START.getCode());
        def.setNodes(List.of(startNode));
        when(versionService.load(any(), any())).thenReturn(def);

        scheduler.scan();

        // 特殊节点且 handler 为空：不投 worker，直达成功回调
        verify(worker, never()).submit(any(), any());
        verify(engineService).onSuccess(eq(INSTANCE_CODE), eq("A"), any());
        verify(logService).log(eq(INSTANCE_CODE), eq("A"), eq(1), eq(ExecutionEvent.CLAIM), isNull(), anyString());
    }

    @Test
    void scan_specialNodeWithHandler_submitsToWorker() {
        DagInstance instance = instance();
        DagNodeInstance node = node("A", null);
        when(instanceMapper.listRunning()).thenReturn(List.of(instance));
        when(nodeMapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(node));
        when(readyCalculator.readyNodes(any(), any(), any(), any())).thenReturn(Set.of("A"));
        when(nodeMapper.casClaim(any(NodeInstanceLeaseDto.class))).thenReturn(1);
        DagDefModel def = new DagDefModel();
        NodeDef startNode = new NodeDef();
        startNode.setCode("A");
        startNode.setNodeType(NodeType.START.getCode());
        startNode.setHandler(SystemHandler.START.getCode());   // 特殊节点配置了系统 handler，统一走 worker 执行链路
        def.setNodes(List.of(startNode));
        when(versionService.load(any(), any())).thenReturn(def);

        scheduler.scan();

        // 特殊节点带 handler：提交 worker 由 handler 执行，不再直达成功
        ArgumentCaptor<DagNodeInstance> captor = ArgumentCaptor.forClass(DagNodeInstance.class);
        verify(worker).submit(captor.capture(), eq(instance));
        assertEquals("A", captor.getValue().getNodeCode());
        verify(engineService, never()).onSuccess(any(), any(), any());
        verify(logService).log(eq(INSTANCE_CODE), eq("A"), eq(1), eq(ExecutionEvent.CLAIM), isNull(), anyString());
    }

    @Test
    void scan_claimFailed_skipsSubmit() {
        DagInstance instance = instance();
        DagNodeInstance node = node("A", null);
        when(instanceMapper.listRunning()).thenReturn(List.of(instance));
        when(nodeMapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(node));
        when(readyCalculator.readyNodes(any(), any(), any(), any())).thenReturn(Set.of("A"));
        when(nodeMapper.casClaim(any(NodeInstanceLeaseDto.class))).thenReturn(0);

        scheduler.scan();

        verify(worker, never()).submit(any(), any());
        verify(engineService, never()).onSuccess(any(), any(), any());
        verify(logService, never()).log(any(), any(), any(), any(), any(), any());
    }

    @Test
    void scan_notReadyNode_skipped() {
        DagInstance instance = instance();
        DagNodeInstance node = node("A", null);
        when(instanceMapper.listRunning()).thenReturn(List.of(instance));
        when(nodeMapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(node));
        when(readyCalculator.readyNodes(any(), any(), any(), any())).thenReturn(Set.of());

        scheduler.scan();

        verify(nodeMapper, never()).casClaim(any(NodeInstanceLeaseDto.class));
        verify(worker, never()).submit(any(), any());
    }

    @Test
    void scan_batchSizeLimitsClaims() {
        properties.getScheduler().setBatchSize(1);
        DagInstance instance = instance();
        DagNodeInstance a = node("A", null);
        DagNodeInstance b = node("B", null);
        when(instanceMapper.listRunning()).thenReturn(List.of(instance));
        when(nodeMapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(a, b));
        when(readyCalculator.readyNodes(any(), any(), any(), any())).thenReturn(Set.of("A", "B"));
        when(nodeMapper.casClaim(any(NodeInstanceLeaseDto.class))).thenReturn(1);

        scheduler.scan();

        verify(nodeMapper, times(1)).casClaim(any(NodeInstanceLeaseDto.class));
        verify(worker, times(1)).submit(any(), any());
    }

    @Test
    void scan_reclaimsExpiredLease() {
        DagInstance instance = instance();
        DagNodeInstance expired = node("A", null);
        expired.setStatus("RUNNING");
        expired.setLeaseOwner("other-worker");
        when(instanceMapper.listRunning()).thenReturn(List.of());
        when(nodeMapper.listExpiredLease(any())).thenReturn(List.of(expired));
        when(nodeMapper.reclaimExpiredLease(any())).thenReturn(1);

        scheduler.scan();

        verify(nodeMapper).reclaimExpiredLease(any());
        // 回收日志批量落库：单次 logBatch，事件与 worker 与逐条写入一致
        ArgumentCaptor<List<com.wkclz.micro.dag.bean.entity.DagExecutionLog>> logCap = logBatchCaptor();
        verify(logService).logBatch(logCap.capture());
        assertEquals(1, logCap.getValue().size());
        assertEquals(ExecutionEvent.LEASE_RECLAIM.name(), logCap.getValue().get(0).getEvent());
        assertEquals("other-worker", logCap.getValue().get(0).getWorker());
        // 回收后 PENDING，本轮不再领取（无运行实例）
        verify(worker, never()).submit(any(), any());
    }

    @Test
    void scan_instanceError_continuesOthers() {
        DagInstance bad = instance();
        bad.setDagCode("d1");
        DagInstance good = instance();
        good.setDagCode("d2");
        good.setInstanceCode("INST20261114000002");
        DagNodeInstance node = node("A", null);
        when(instanceMapper.listRunning()).thenReturn(List.of(bad, good));
        when(nodeMapper.listByInstanceCode(anyString())).thenReturn(List.of(node));
        when(versionService.load(eq("d1"), any())).thenThrow(new IllegalStateException("boom"));
        when(versionService.load(eq("d2"), any())).thenReturn(new DagDefModel());
        when(readyCalculator.readyNodes(any(), any(), any(), any())).thenReturn(Set.of("A"));
        when(nodeMapper.casClaim(any(NodeInstanceLeaseDto.class))).thenReturn(1);

        scheduler.scan();

        verify(worker, times(1)).submit(any(), any());
    }

    @Test
    void init_logs() {
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> scheduler.init());
    }

    @Test
    void scan_reclaimsExpiredLease_exhausted_failLog() {
        // attempt > maxRetry 视为重试耗尽：回收事件记 FAIL 而非 LEASE_RECLAIM
        DagNodeInstance expired = node("A", null);
        expired.setStatus("RUNNING");
        expired.setAttempt(3);
        expired.setMaxRetry(2);
        expired.setLeaseOwner("other-worker");
        when(instanceMapper.listRunning()).thenReturn(List.of());
        when(nodeMapper.listExpiredLease(any())).thenReturn(List.of(expired));
        when(nodeMapper.reclaimExpiredLease(any())).thenReturn(1);

        scheduler.scan();

        ArgumentCaptor<List<com.wkclz.micro.dag.bean.entity.DagExecutionLog>> logCap = logBatchCaptor();
        verify(logService).logBatch(logCap.capture());
        assertEquals(1, logCap.getValue().size());
        assertEquals(ExecutionEvent.FAIL.name(), logCap.getValue().get(0).getEvent());
        assertEquals("{\"error\":\"租约过期回收，重试次数已耗尽\"}", logCap.getValue().get(0).getDetailJson());
    }

    @Test
    void scan_defMissingClaimedNode_fallsBackToWorker() {
        // 定义中无该节点（历史遗留节点）：按 NORMAL 走 worker 执行链路
        DagInstance instance = instance();
        DagNodeInstance node = node("A", null);
        when(instanceMapper.listRunning()).thenReturn(List.of(instance));
        when(nodeMapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(node));
        when(readyCalculator.readyNodes(any(), any(), any(), any())).thenReturn(Set.of("A"));
        when(nodeMapper.casClaim(any(NodeInstanceLeaseDto.class))).thenReturn(1);
        DagDefModel def = new DagDefModel();
        NodeDef other = new NodeDef();
        other.setCode("X");
        def.setNodes(List.of(other));
        when(versionService.load(any(), any())).thenReturn(def);

        scheduler.scan();

        verify(worker).submit(any(DagNodeInstance.class), eq(instance));
        verify(engineService, never()).onSuccess(any(), any(), any());
    }

    private DagInstance instance() {
        DagInstance instance = new DagInstance();
        instance.setInstanceCode(INSTANCE_CODE);
        instance.setDagCode("d1");
        instance.setDagVersion(1);
        instance.setStatus("RUNNING");
        return instance;
    }

    /** 批量日志捕获（logBatch 参数为 List，捕获器需 unchecked 转型） */
    @SuppressWarnings("unchecked")
    private ArgumentCaptor<List<com.wkclz.micro.dag.bean.entity.DagExecutionLog>> logBatchCaptor() {
        return ArgumentCaptor.forClass((Class) List.class);
    }

    private DagNodeInstance node(String nodeCode, Long timeoutMs) {
        DagNodeInstance node = new DagNodeInstance();
        node.setId(1L);
        node.setInstanceCode(INSTANCE_CODE);
        node.setNodeCode(nodeCode);
        node.setHandler("h_" + nodeCode);
        node.setStatus("PENDING");
        node.setAttempt(null);
        node.setTimeoutMs(timeoutMs);
        node.setVersion(0);
        return node;
    }
}
