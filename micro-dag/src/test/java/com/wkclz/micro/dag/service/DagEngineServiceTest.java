package com.wkclz.micro.dag.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.dag.bean.constant.DagConstants;
import com.wkclz.micro.dag.bean.entity.DagNodeInstance;
import com.wkclz.micro.dag.bean.entity.DagInstance;
import com.wkclz.micro.dag.bean.enums.ExecutionEvent;
import com.wkclz.micro.dag.cache.DagRedisPublisher;
import com.wkclz.micro.dag.core.DagExpressionEvaluator;
import com.wkclz.micro.dag.core.DagReadyCalculator;
import com.wkclz.micro.dag.core.DagRetryCalculator;
import com.wkclz.micro.dag.mapper.DagNodeInstanceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DagEngineServiceTest {

    private static final String INSTANCE_CODE = "INST20261114000001";
    private static final String NODE_CODE = "N_pay";

    private DagEngineService engine;
    private DagNodeInstanceMapper nodeMapper;
    private DagInstanceService instanceService;
    private DagProcessVersionService versionService;
    private DagExecutionLogService logService;
    private DagRedisPublisher publisher;
    private DagReadyCalculator readyCalculator;

    @BeforeEach
    void setUp() {
        nodeMapper = mock(DagNodeInstanceMapper.class);
        instanceService = mock(DagInstanceService.class);
        versionService = mock(DagProcessVersionService.class);
        logService = mock(DagExecutionLogService.class);
        publisher = mock(DagRedisPublisher.class);
        readyCalculator = new DagReadyCalculator();
        ReflectionTestUtils.setField(readyCalculator, "evaluator", new DagExpressionEvaluator());
        engine = new DagEngineService();
        ReflectionTestUtils.setField(engine, "instanceService", instanceService);
        ReflectionTestUtils.setField(engine, "versionService", versionService);
        ReflectionTestUtils.setField(engine, "logService", logService);
        ReflectionTestUtils.setField(engine, "readyCalculator", readyCalculator);
        ReflectionTestUtils.setField(engine, "retryCalculator", new DagRetryCalculator());
        ReflectionTestUtils.setField(engine, "publisher", publisher);
        ReflectionTestUtils.setField(engine, "mapper", nodeMapper);
    }

    @Test
    void onSuccess_duplicateCallback_ignored() {
        // 节点已非 RUNNING（防重投递）
        DagNodeInstance node = new DagNodeInstance();
        node.setId(1L);
        node.setInstanceCode(INSTANCE_CODE);
        node.setNodeCode(NODE_CODE);
        node.setStatus("SUCCESS");
        when(nodeMapper.selectOneByEntity(any())).thenReturn(node);

        assertDoesNotThrow(() -> engine.onSuccess(INSTANCE_CODE, NODE_CODE, Map.of()));
        Mockito.verify(nodeMapper, Mockito.never()).updateById(any());
    }

    @Test
    void onFailure_retryExhausted_failed() {
        DagNodeInstance node = new DagNodeInstance();
        node.setId(1L);
        node.setInstanceCode(INSTANCE_CODE);
        node.setNodeCode(NODE_CODE);
        node.setStatus("RUNNING");
        node.setAttempt(3);
        node.setMaxRetry(2);
        node.setBackoff("FIXED");
        node.setIntervalSec(30);
        when(nodeMapper.selectOneByEntity(any())).thenReturn(node);

        engine.onFailure(INSTANCE_CODE, NODE_CODE, ExecutionEvent.FAIL, "boom", null);

        Mockito.verify(nodeMapper).updateById(any());
        Mockito.verify(instanceService, Mockito.never()).updateById(any());
    }

    @Test
    void onFailure_explicitOutput_writtenOnRetryingPath() {
        // 显式失败未耗尽重试 → RETRYING，output 仍写入 output_json
        DagNodeInstance node = new DagNodeInstance();
        node.setId(1L);
        node.setInstanceCode(INSTANCE_CODE);
        node.setNodeCode(NODE_CODE);
        node.setStatus("RUNNING");
        node.setAttempt(1);
        node.setMaxRetry(2);
        node.setBackoff("FIXED");
        node.setIntervalSec(30);
        when(nodeMapper.selectOneByEntity(any())).thenReturn(node);

        engine.onFailure(INSTANCE_CODE, NODE_CODE, ExecutionEvent.FAIL, "boom", Map.of("msg", "业务校验失败"));

        ArgumentCaptor<DagNodeInstance> captor = ArgumentCaptor.forClass(DagNodeInstance.class);
        Mockito.verify(nodeMapper).updateById(captor.capture());
        assertEquals("RETRYING", captor.getValue().getStatus());
        assertEquals("{\"msg\":\"业务校验失败\"}", captor.getValue().getOutputJson());
    }

    @Test
    void onFailure_explicitOutput_writtenOnFailedPath() {
        // 重试耗尽 → FAILED，output 仍写入 output_json
        DagNodeInstance node = new DagNodeInstance();
        node.setId(1L);
        node.setInstanceCode(INSTANCE_CODE);
        node.setNodeCode(NODE_CODE);
        node.setStatus("RUNNING");
        node.setAttempt(3);
        node.setMaxRetry(2);
        node.setBackoff("FIXED");
        node.setIntervalSec(30);
        when(nodeMapper.selectOneByEntity(any())).thenReturn(node);

        engine.onFailure(INSTANCE_CODE, NODE_CODE, ExecutionEvent.FAIL, "boom", Map.of("k", "v"));

        ArgumentCaptor<DagNodeInstance> captor = ArgumentCaptor.forClass(DagNodeInstance.class);
        Mockito.verify(nodeMapper).updateById(captor.capture());
        assertEquals("FAILED", captor.getValue().getStatus());
        assertEquals("{\"k\":\"v\"}", captor.getValue().getOutputJson());
    }

    @Test
    void onFailure_nullOutput_keepsOriginalOutputJson() {
        // output 为 null 不覆盖原字段（TIMEOUT/异常路径语义）
        DagNodeInstance node = new DagNodeInstance();
        node.setId(1L);
        node.setInstanceCode(INSTANCE_CODE);
        node.setNodeCode(NODE_CODE);
        node.setStatus("RUNNING");
        node.setAttempt(3);
        node.setMaxRetry(2);
        node.setBackoff("FIXED");
        node.setOutputJson("{\"prev\":1}");
        when(nodeMapper.selectOneByEntity(any())).thenReturn(node);

        engine.onFailure(INSTANCE_CODE, NODE_CODE, ExecutionEvent.TIMEOUT, "timeout", null);

        ArgumentCaptor<DagNodeInstance> captor = ArgumentCaptor.forClass(DagNodeInstance.class);
        Mockito.verify(nodeMapper).updateById(captor.capture());
        assertEquals("{\"prev\":1}", captor.getValue().getOutputJson());
    }

    @Test
    void onSuccess_unknownNode_throws() {
        when(nodeMapper.selectOneByEntity(any())).thenReturn(null);
        assertThrows(ValidationException.class, () -> engine.onSuccess(INSTANCE_CODE, "N_ghost", null));
    }

    @Test
    void onFailure_notRunning_ignored() {
        // 防重投递：非 RUNNING 节点的失败回调直接忽略
        DagNodeInstance node = node("a", "SUCCESS");
        when(nodeMapper.selectOneByEntity(any())).thenReturn(node);

        assertDoesNotThrow(() -> engine.onFailure(INSTANCE_CODE, "a", ExecutionEvent.FAIL, "boom", null));
        Mockito.verify(nodeMapper, Mockito.never()).updateById(any());
        Mockito.verify(publisher, Mockito.never()).wakeUp();
    }

    @Test
    void onInterrupted_notRunning_ignored() {
        DagNodeInstance node = node("a", "FAILED");
        when(nodeMapper.selectOneByEntity(any())).thenReturn(node);

        assertDoesNotThrow(() -> engine.onInterrupted(INSTANCE_CODE, "a"));
        Mockito.verify(nodeMapper, Mockito.never()).updateById(any());
        Mockito.verify(publisher, Mockito.never()).wakeUp();
    }

    @Test
    void instanceTerminalStatus_helper() {
        // 直接复用 DagReadyCalculator 已测逻辑，此处仅防回归
        DagReadyCalculator calc = new DagReadyCalculator();
        ReflectionTestUtils.setField(calc, "evaluator", new DagExpressionEvaluator());
        Optional<String> s = calc
            .instanceTerminalStatus(Map.of("a", com.wkclz.micro.dag.bean.enums.NodeStatus.FAILED));
        assertEquals("FAILED", s.get());
    }

    /** @Resource 字段注入的手工装配（advance 链路所需依赖） */
    private DagEngineService fullEngine(DagNodeInstance callbackNode, List<DagNodeInstance> nodes,
                                        com.wkclz.micro.dag.bean.dto.DagDefModel def) {
        DagEngineService engine = new DagEngineService();
        ReflectionTestUtils.setField(engine, "instanceService", instanceService);
        ReflectionTestUtils.setField(engine, "versionService", versionService);
        ReflectionTestUtils.setField(engine, "logService", logService);
        ReflectionTestUtils.setField(engine, "readyCalculator", readyCalculator);
        ReflectionTestUtils.setField(engine, "retryCalculator", new DagRetryCalculator());
        ReflectionTestUtils.setField(engine, "publisher", publisher);
        ReflectionTestUtils.setField(engine, "mapper", nodeMapper);
        DagInstance running = new DagInstance();
        running.setInstanceCode(INSTANCE_CODE);
        running.setDagCode("d1");
        running.setDagVersion(1);
        running.setStatus("RUNNING");
        when(instanceService.selectOneByEntity(any())).thenReturn(running);
        when(nodeMapper.selectOneByEntity(any())).thenReturn(callbackNode);
        when(nodeMapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(nodes);
        when(versionService.load("d1", 1)).thenReturn(def);
        return engine;
    }

    private DagNodeInstance node(String code, String status) {
        DagNodeInstance n = new DagNodeInstance();
        n.setId(1L);
        n.setInstanceCode(INSTANCE_CODE);
        n.setNodeCode(code);
        n.setStatus(status);
        n.setAttempt(1);
        return n;
    }

    /** 最小可用定义：仅节点骨架（advance 内 cascadeSkips/terminal 需遍历 nodes） */
    private com.wkclz.micro.dag.bean.dto.DagDefModel defOf(String... codes) {
        com.wkclz.micro.dag.bean.dto.DagDefModel def = new com.wkclz.micro.dag.bean.dto.DagDefModel();
        java.util.List<com.wkclz.micro.dag.bean.dto.NodeDef> nodes = new java.util.ArrayList<>();
        for (String code : codes) {
            com.wkclz.micro.dag.bean.dto.NodeDef n = new com.wkclz.micro.dag.bean.dto.NodeDef();
            n.setCode(code);
            nodes.add(n);
        }
        def.setNodes(nodes);
        return def;
    }

    @Test
    void onSuccess_fullPath_nodeSuccessAndInstanceTerminal() {
        // 全成功链路：节点落 SUCCESS → advance 实例终态 SUCCESS → 唤醒调度
        DagNodeInstance n1 = node("a", "RUNNING");
        DagEngineService engine = fullEngine(n1, List.of(n1), defOf("a"));

        engine.onSuccess(INSTANCE_CODE, "a", Map.of("rows", 1));

        ArgumentCaptor<DagNodeInstance> cap = ArgumentCaptor.forClass(DagNodeInstance.class);
        Mockito.verify(nodeMapper).updateById(cap.capture());
        assertEquals("SUCCESS", cap.getValue().getStatus());
        assertEquals("{\"rows\":1}", cap.getValue().getOutputJson());
        Mockito.verify(logService).log(Mockito.eq(INSTANCE_CODE), Mockito.eq("a"), Mockito.eq(1),
            Mockito.eq(ExecutionEvent.SUCCESS), Mockito.isNull(), Mockito.any());
        Mockito.verify(instanceService).updateById(any());
        Mockito.verify(publisher).wakeUp();
        // 无级联跳过（skips 为空）：批量跳过方法不被调用
        Mockito.verify(nodeMapper, Mockito.never()).cascadeSkipNodes(any(), any(), any());
    }

    @Test
    void onInterrupted_fullPath_manualStopped() {
        DagNodeInstance n1 = node("a", "RUNNING");
        DagEngineService engine = fullEngine(n1, List.of(n1), defOf("a"));

        engine.onInterrupted(INSTANCE_CODE, "a");

        ArgumentCaptor<DagNodeInstance> cap = ArgumentCaptor.forClass(DagNodeInstance.class);
        Mockito.verify(nodeMapper).updateById(cap.capture());
        assertEquals("MANUAL_STOPPED", cap.getValue().getStatus());
        assertEquals("人工中断", cap.getValue().getStopReason());
        Mockito.verify(logService).log(Mockito.eq(INSTANCE_CODE), Mockito.eq("a"), Mockito.eq(1),
            Mockito.eq(ExecutionEvent.INTERRUPT), Mockito.isNull(), Mockito.any());
    }

    @Test
    void onFailure_nullAttempt_defaultsToOneAndRetrying() {
        DagNodeInstance n1 = node("a", "RUNNING");
        n1.setAttempt(null);
        n1.setMaxRetry(1);
        n1.setBackoff("FIXED");
        DagEngineService engine = fullEngine(n1, List.of(n1), defOf("a"));

        engine.onFailure(INSTANCE_CODE, "a", ExecutionEvent.FAIL, "boom", null);

        ArgumentCaptor<DagNodeInstance> cap = ArgumentCaptor.forClass(DagNodeInstance.class);
        Mockito.verify(nodeMapper).updateById(cap.capture());
        assertEquals("RETRYING", cap.getValue().getStatus());
        // attempt 回调入参为 null：按 1 计算（不回填实体，实体 attempt 由调度领取时维护）
        assertNotNull(cap.getValue().getNextRetryTime());
        Mockito.verify(logService).log(Mockito.eq(INSTANCE_CODE), Mockito.eq("a"), Mockito.eq(1),
            Mockito.eq(ExecutionEvent.RETRY_SCHEDULED), Mockito.any(), Mockito.any());
    }

    @Test
    void onFailure_overlongError_truncatedToLimit() {
        DagNodeInstance n1 = node("a", "RUNNING");
        n1.setAttempt(1);
        n1.setMaxRetry(0);
        n1.setBackoff("FIXED");
        DagEngineService engine = fullEngine(n1, List.of(n1), defOf("a"));

        engine.onFailure(INSTANCE_CODE, "a", ExecutionEvent.FAIL, "x".repeat(1500), null);

        ArgumentCaptor<DagNodeInstance> cap = ArgumentCaptor.forClass(DagNodeInstance.class);
        Mockito.verify(nodeMapper).updateById(cap.capture());
        assertEquals(1000, cap.getValue().getErrorMsg().length());
    }

    @Test
    void advance_cascadeSkips_updatesNodesAndLogsSkip() {
        // a SUCCESS、条件边 a->c 求值 false → c 级联 SKIPPED，b 普通边等待保持 PENDING
        DagNodeInstance a = node("a", "SUCCESS");
        DagNodeInstance b = node("b", "PENDING");
        DagNodeInstance c = node("c", "PENDING");
        com.wkclz.micro.dag.bean.dto.DagDefModel def = new com.wkclz.micro.dag.bean.dto.DagDefModel();
        com.wkclz.micro.dag.bean.dto.NodeDef na = new com.wkclz.micro.dag.bean.dto.NodeDef();
        na.setCode("a");
        com.wkclz.micro.dag.bean.dto.NodeDef nb = new com.wkclz.micro.dag.bean.dto.NodeDef();
        nb.setCode("b");
        com.wkclz.micro.dag.bean.dto.NodeDef nc = new com.wkclz.micro.dag.bean.dto.NodeDef();
        nc.setCode("c");
        com.wkclz.micro.dag.bean.dto.EdgeDef ab = new com.wkclz.micro.dag.bean.dto.EdgeDef();
        ab.setFromCode("a");
        ab.setToCode("b");
        com.wkclz.micro.dag.bean.dto.EdgeDef ac = new com.wkclz.micro.dag.bean.dto.EdgeDef();
        ac.setFromCode("a");
        ac.setToCode("c");
        ac.setType("CONDITION");
        ac.setWhenExpr("${ctx.t} == 'x'");
        def.setNodes(List.of(na, nb, nc));
        def.setEdges(List.of(ab, ac));
        DagEngineService engine = fullEngine(node("a", "SUCCESS"), List.of(a, b, c), def);

        engine.advance(INSTANCE_CODE);

        // 级联跳过批量更新：单次 cascadeSkipNodes，命中节点编码 c，原因常量
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> codesCap = ArgumentCaptor.forClass((Class) List.class);
        Mockito.verify(nodeMapper).cascadeSkipNodes(Mockito.eq(INSTANCE_CODE), codesCap.capture(),
            Mockito.eq(DagConstants.CASCADE_SKIP_REASON));
        assertEquals(List.of("c"), codesCap.getValue());
        Mockito.verify(nodeMapper, Mockito.never()).updateById(any());
        // SKIP 日志批量落库：单次 logBatch，节点编码与事件与逐条写入一致
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<com.wkclz.micro.dag.bean.entity.DagExecutionLog>> logCaptor =
            ArgumentCaptor.forClass((Class) List.class);
        Mockito.verify(logService, Mockito.times(1)).logBatch(logCaptor.capture());
        assertEquals(1, logCaptor.getValue().size());
        assertEquals("c", logCaptor.getValue().get(0).getNodeCode());
        assertEquals(ExecutionEvent.SKIP.name(), logCaptor.getValue().get(0).getEvent());
        // 无失败在途：实例未终态，仅唤醒调度
        Mockito.verify(instanceService, Mockito.never()).updateById(any());
        Mockito.verify(publisher).wakeUp();
    }

    @Test
    void advance_instanceNotRunning_skips() {
        DagInstance stopped = new DagInstance();
        stopped.setInstanceCode(INSTANCE_CODE);
        stopped.setStatus("STOPPED");
        when(instanceService.selectOneByEntity(any())).thenReturn(stopped);

        engine.advance(INSTANCE_CODE);

        Mockito.verify(nodeMapper, Mockito.never()).listByInstanceCode(any());
        Mockito.verify(publisher, Mockito.never()).wakeUp();
    }
}
