package com.wkclz.micro.dag.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.dag.bean.constant.DagConstants;
import com.wkclz.micro.dag.bean.dto.DagDefModel;
import com.wkclz.micro.dag.bean.dto.EdgeDef;
import com.wkclz.micro.dag.bean.entity.DagInstance;
import com.wkclz.micro.dag.bean.entity.DagNodeInstance;
import com.wkclz.micro.dag.bean.enums.ExecutionEvent;
import com.wkclz.micro.dag.bean.req.InstanceRerunFromReq;
import com.wkclz.micro.dag.bean.req.NodeInterveneReq;
import com.wkclz.micro.dag.cache.DagRedisPublisher;
import com.wkclz.micro.dag.mapper.DagNodeInstanceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DagInterventionServiceTest {

    private static final String INSTANCE_CODE = "INST20261114000001";
    private static final String NODE_CODE = "N_pay";

    private DagNodeInstanceMapper mapper;
    private DagInstanceService instanceService;
    private DagProcessVersionService versionService;
    private DagEngineService engine;
    private DagExecutionLogService logService;
    private DagRedisPublisher publisher;
    private DagInterventionService service;

    @BeforeEach
    void setUp() {
        mapper = mock(DagNodeInstanceMapper.class);
        instanceService = mock(DagInstanceService.class);
        versionService = mock(DagProcessVersionService.class);
        engine = mock(DagEngineService.class);
        logService = mock(DagExecutionLogService.class);
        publisher = mock(DagRedisPublisher.class);
        service = new DagInterventionService();
        ReflectionTestUtils.setField(service, "instanceService", instanceService);
        ReflectionTestUtils.setField(service, "versionService", versionService);
        ReflectionTestUtils.setField(service, "engine", engine);
        ReflectionTestUtils.setField(service, "logService", logService);
        ReflectionTestUtils.setField(service, "publisher", publisher);
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void interrupt_running_setsFlagAndBroadcasts() {
        DagNodeInstance node = node(NODE_CODE, "RUNNING", 1);
        when(mapper.selectOneByEntity(any())).thenReturn(node);

        service.interrupt(INSTANCE_CODE, NODE_CODE);

        assertEquals(1, node.getInterruptFlag());
        verify(mapper).updateById(node);
        verify(publisher).publishInterrupt(INSTANCE_CODE, NODE_CODE);
    }

    @Test
    void interrupt_notRunning_throws() {
        when(mapper.selectOneByEntity(any())).thenReturn(node(NODE_CODE, "SUCCESS", 1));

        assertThrows(ValidationException.class, () -> service.interrupt(INSTANCE_CODE, NODE_CODE));
        verify(publisher, never()).publishInterrupt(any(), any());
    }

    @Test
    void params_running_throws() {
        when(mapper.selectOneByEntity(any())).thenReturn(node(NODE_CODE, "RUNNING", 1));

        assertThrows(ValidationException.class, () -> service.params(req(null)));
    }

    @Test
    void params_updatesInput() {
        DagNodeInstance node = node(NODE_CODE, "FAILED", 1);
        when(mapper.selectOneByEntity(any())).thenReturn(node);

        service.params(req(null));

        assertEquals("{\"k\":\"v\"}", node.getInputParamsJson());
        verify(mapper).updateById(node);
    }

    @Test
    void skip_setsSkippedAndAdvances() {
        DagNodeInstance node = node(NODE_CODE, "FAILED", 1);
        when(mapper.selectOneByEntity(any())).thenReturn(node);

        service.skip(req(null));

        assertEquals("SKIPPED", node.getStatus());
        assertEquals("人工跳过", node.getSkipReason());
        verify(logService).log(eq(INSTANCE_CODE), eq(NODE_CODE), eq(1), eq(ExecutionEvent.SKIP), eq(null), eq(null));
        verify(engine).advance(INSTANCE_CODE);
    }

    @Test
    void skip_running_throws() {
        when(mapper.selectOneByEntity(any())).thenReturn(node(NODE_CODE, "RUNNING", 1));

        assertThrows(ValidationException.class, () -> service.skip(req(null)));
    }

    @Test
    void skip_rescuesCascadedSkippedDownstream() {
        // 下游存在级联原因（上游分支条件不满足）的 SKIPPED 节点 → skip 补救：重置 PENDING、FAILED 实例回 RUNNING
        DagNodeInstance failed = node(NODE_CODE, "FAILED", 1);
        when(mapper.selectOneByEntity(any())).thenReturn(failed);
        DagInstance failedInstance = instance("FAILED");
        when(instanceService.selectOneByEntity(any())).thenReturn(failedInstance);
        DagDefModel def = new DagDefModel();
        def.setEdges(List.of(edge(NODE_CODE, "down1")));
        when(versionService.load("d1", 1)).thenReturn(def);
        DagNodeInstance cascaded = node("down1", "SKIPPED", null);
        cascaded.setSkipReason("上游分支条件不满足");
        when(mapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(failed, cascaded));

        service.skip(req(null));

        // 跳过补救批量重置：单次 resetForRescue，命中节点编码 down1，级联原因
        ArgumentCaptor<List<String>> codesCap = stringListCaptor();
        verify(mapper).resetForRescue(eq(INSTANCE_CODE), codesCap.capture(), eq(DagConstants.CASCADE_SKIP_REASON));
        assertEquals(List.of("down1"), codesCap.getValue());
        assertEquals("RUNNING", failedInstance.getStatus());
        // 补救日志批量落库：单次 logBatch 记 1 条 RESET
        ArgumentCaptor<List<com.wkclz.micro.dag.bean.entity.DagExecutionLog>> logCap = logBatchCaptor();
        verify(logService, times(1)).logBatch(logCap.capture());
        assertEquals(1, logCap.getValue().size());
        assertEquals(ExecutionEvent.RESET.name(), logCap.getValue().get(0).getEvent());
        verify(engine).advance(INSTANCE_CODE);
    }

    @Test
    void skip_keepsManuallySkippedDownstream() {
        // 下游为人工跳过（非级联）时不得误重置；skip 表达继续意图，FAILED 实例仍回 RUNNING
        DagNodeInstance failed = node(NODE_CODE, "FAILED", 1);
        when(mapper.selectOneByEntity(any())).thenReturn(failed);
        DagInstance failedInstance = instance("FAILED");
        when(instanceService.selectOneByEntity(any())).thenReturn(failedInstance);
        DagDefModel def = new DagDefModel();
        def.setEdges(List.of(edge(NODE_CODE, "down1")));
        when(versionService.load("d1", 1)).thenReturn(def);
        DagNodeInstance manual = node("down1", "SKIPPED", 0);
        manual.setSkipReason("人工跳过");
        when(mapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(failed, manual));

        service.skip(req(null));

        assertEquals("SKIPPED", manual.getStatus());
        assertEquals("RUNNING", failedInstance.getStatus());
        // 下游均为人工跳过（无级联节点）：补救批量方法不被调用，RESET 日志收集为空列表，logBatch 空列表跳过（不落库）
        verify(mapper, never()).resetForRescue(any(), any(), any());
        ArgumentCaptor<List<com.wkclz.micro.dag.bean.entity.DagExecutionLog>> logCap = logBatchCaptor();
        verify(logService, times(1)).logBatch(logCap.capture());
        assertTrue(logCap.getValue().isEmpty());
    }

    @Test
    void skip_failedNode_pendingDownstream_resumesInstance() {
        // 失败下游等待语义：下游保持 PENDING → skip 失败节点后实例回 RUNNING，下游由调度器继续推进
        DagNodeInstance failed = node(NODE_CODE, "FAILED", 1);
        when(mapper.selectOneByEntity(any())).thenReturn(failed);
        DagInstance failedInstance = instance("FAILED");
        when(instanceService.selectOneByEntity(any())).thenReturn(failedInstance);
        DagDefModel def = new DagDefModel();
        def.setEdges(List.of(edge(NODE_CODE, "down1")));
        when(versionService.load("d1", 1)).thenReturn(def);
        DagNodeInstance pending = node("down1", "PENDING", 0);
        when(mapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(failed, pending));

        service.skip(req(null));

        assertEquals("PENDING", pending.getStatus());
        assertEquals("RUNNING", failedInstance.getStatus());
        verify(engine).advance(INSTANCE_CODE);
    }

    @Test
    void reset_defaultKeepsParams_clearsResults() {
        DagNodeInstance node = node(NODE_CODE, "FAILED", 2);
        node.setOutputJson("{}");
        node.setErrorMsg("boom");
        node.setInputParamsJson("{\"k\":\"v\"}");
        when(mapper.selectOneByEntity(any())).thenReturn(node);

        service.reset(req(false));

        assertEquals("PENDING", node.getStatus());
        assertEquals(null, node.getOutputJson());
        assertEquals(null, node.getErrorMsg());
        assertEquals("{\"k\":\"v\"}", node.getInputParamsJson());
        verify(logService).log(eq(INSTANCE_CODE), eq(NODE_CODE), eq(2), eq(ExecutionEvent.RESET), eq(null), eq(null));
    }

    @Test
    void reset_clearParamsClearsInput() {
        DagNodeInstance node = node(NODE_CODE, "SUCCESS", 2);
        node.setInputParamsJson("{\"k\":\"v\"}");
        when(mapper.selectOneByEntity(any())).thenReturn(node);

        service.reset(req(true));

        assertEquals("PENDING", node.getStatus());
        assertEquals(null, node.getInputParamsJson());
    }

    @Test
    void rerun_resetsAndResumesInstance() {
        DagNodeInstance node = node(NODE_CODE, "FAILED", 2);
        when(mapper.selectOneByEntity(any())).thenReturn(node);
        DagInstance instance = instance("FAILED");
        when(instanceService.selectOneByEntity(any())).thenReturn(instance);

        service.rerun(rerunReq(null));

        assertEquals("PENDING", node.getStatus());
        assertEquals(1, node.getCleanupFlag());
        assertEquals(0, node.getInterruptFlag());
        assertEquals("RUNNING", instance.getStatus());
        verify(instanceService).updateById(any());
        verify(publisher).wakeUp();
    }

    @Test
    void rerun_withParams_updatesInput() {
        DagNodeInstance node = node(NODE_CODE, "FAILED", 2);
        node.setInputParamsJson("{\"old\":1}");
        when(mapper.selectOneByEntity(any())).thenReturn(node);
        when(instanceService.selectOneByEntity(any())).thenReturn(instance("FAILED"));

        service.rerun(rerunReq("{\"k\":\"v\"}"));

        assertEquals("{\"k\":\"v\"}", node.getInputParamsJson());
        assertEquals("PENDING", node.getStatus());
    }

    @Test
    void rerun_withInvalidParams_throws() {
        DagNodeInstance node = node(NODE_CODE, "FAILED", 2);
        when(mapper.selectOneByEntity(any())).thenReturn(node);

        assertThrows(ValidationException.class, () -> service.rerun(rerunReq("not-json")));

        assertEquals("FAILED", node.getStatus());
        verify(mapper, never()).updateById(any());
    }

    @Test
    void rerun_noHistory_noCleanupFlag() {
        DagNodeInstance node = node(NODE_CODE, "SKIPPED", null);
        when(mapper.selectOneByEntity(any())).thenReturn(node);
        when(instanceService.selectOneByEntity(any())).thenReturn(instance("FAILED"));

        service.rerun(rerunReq(null));

        assertEquals(0, node.getCleanupFlag());
    }

    @Test
    void rerun_running_throws() {
        when(mapper.selectOneByEntity(any())).thenReturn(node(NODE_CODE, "RUNNING", 1));

        assertThrows(ValidationException.class, () -> service.rerun(rerunReq(null)));
    }

    @Test
    void rerunFrom_resetsDownstreamClosure_only() {
        // A → B → C 链，D 独立；从 A 重跑应重置 A/B/C，保留 D 与参数
        when(instanceService.selectOneByEntity(any())).thenReturn(instance("FAILED"));
        DagDefModel def = new DagDefModel();
        def.setEdges(List.of(edge("A", "B"), edge("B", "C")));
        when(versionService.load("d1", 1)).thenReturn(def);
        DagNodeInstance a = node("A", "SUCCESS", 1);
        DagNodeInstance b = node("B", "SUCCESS", 1);
        DagNodeInstance c = node("C", "FAILED", 1);
        DagNodeInstance d = node("D", "SUCCESS", 1);
        when(mapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(a, b, c, d));

        service.rerunFrom(rerunFromReq(null));

        // 闭包内 A/B/C 一次批量重置（无状态过滤），D 不受影响
        ArgumentCaptor<List<String>> codesCap = stringListCaptor();
        verify(mapper).resetForRerun(eq(INSTANCE_CODE), codesCap.capture());
        assertEquals(List.of("A", "B", "C"), codesCap.getValue());
        assertEquals("SUCCESS", d.getStatus());
        // 下游 reset 日志批量落库：单次 logBatch 记 3 条 RESET
        ArgumentCaptor<List<com.wkclz.micro.dag.bean.entity.DagExecutionLog>> logCap = logBatchCaptor();
        verify(logService, times(1)).logBatch(logCap.capture());
        assertEquals(3, logCap.getValue().size());
        verify(instanceService).updateById(any());
        verify(publisher).wakeUp();
    }

    @Test
    void rerunFrom_withParams_updatesInstanceParams() {
        DagInstance instance = instance("FAILED");
        when(instanceService.selectOneByEntity(any())).thenReturn(instance);
        DagDefModel def = new DagDefModel();
        when(versionService.load("d1", 1)).thenReturn(def);
        when(mapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of());

        service.rerunFrom(rerunFromReq("{\"k\":\"v\"}"));

        assertEquals("{\"k\":\"v\"}", instance.getBizParamsJson());
        assertEquals("{\"k\":\"v\"}", instance.getContextJson());
        assertEquals("RUNNING", instance.getStatus());
        // 下游闭包内无节点：批量重置方法不被调用
        verify(mapper, never()).resetForRerun(any(), any());
        verify(instanceService).updateById(instance);
        verify(publisher).wakeUp();
    }

    @Test
    void rerunFrom_withInvalidParams_throws() {
        DagInstance instance = instance("FAILED");
        when(instanceService.selectOneByEntity(any())).thenReturn(instance);

        assertThrows(ValidationException.class, () -> service.rerunFrom(rerunFromReq("not-json")));

        verify(instanceService, never()).updateById(any());
        verify(publisher, never()).wakeUp();
    }

    @Test
    void rerunFrom_runningInstance_throws() {
        when(instanceService.selectOneByEntity(any())).thenReturn(instance("RUNNING"));

        assertThrows(ValidationException.class, () -> service.rerunFrom(rerunFromReq(null)));
    }

    @Test
    void terminate_running_stopsRunningNodes() {
        when(instanceService.selectOneByEntity(any())).thenReturn(instance("RUNNING"));
        DagNodeInstance running = node("A", "RUNNING", 1);
        DagNodeInstance success = node("B", "SUCCESS", 1);
        when(mapper.listByInstanceCode(INSTANCE_CODE)).thenReturn(List.of(running, success));

        service.terminate(INSTANCE_CODE);

        verify(instanceService).updateById(any());
        // RUNNING 节点一次批量置位中断标记，仅 RUNNING 节点广播
        verify(mapper).interruptRunningNodes(INSTANCE_CODE);
        verify(publisher).publishInterrupt(INSTANCE_CODE, "A");
        verify(publisher, never()).publishInterrupt(INSTANCE_CODE, "B");
    }

    @Test
    void terminate_failed_noBroadcast() {
        when(instanceService.selectOneByEntity(any())).thenReturn(instance("FAILED"));

        service.terminate(INSTANCE_CODE);

        verify(instanceService).updateById(any());
        // 非 RUNNING 实例：批量中断方法不被调用
        verify(mapper, never()).interruptRunningNodes(any());
        verify(publisher, never()).publishInterrupt(any(), any());
    }

    @Test
    void terminate_successInstance_throws() {
        when(instanceService.selectOneByEntity(any())).thenReturn(instance("SUCCESS"));

        assertThrows(ValidationException.class, () -> service.terminate(INSTANCE_CODE));
    }

    // ---------- 初始化与存在性/状态校验 ----------

    @Test
    void init_logs() {
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> service.init());
    }

    @Test
    void nodeMissing_throws() {
        // mustExist：节点实例不存在（interrupt/params/skip/reset/rerun 共用同一入口）
        when(mapper.selectOneByEntity(any())).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.params(req(null)));
        assertThrows(ValidationException.class, () -> service.reset(req(null)));
    }

    @Test
    void reset_running_throws() {
        when(mapper.selectOneByEntity(any())).thenReturn(node(NODE_CODE, "RUNNING", 1));

        assertThrows(ValidationException.class, () -> service.reset(req(false)));
    }

    @Test
    void rerunFrom_instanceMissing_throws() {
        when(instanceService.selectOneByEntity(any())).thenReturn(null);

        ValidationException e = assertThrows(ValidationException.class,
            () -> service.rerunFrom(rerunFromReq(null)));
        assertTrue(e.getMessage().contains("实例不存在"));
        verify(publisher, never()).wakeUp();
    }

    @Test
    void terminate_instanceMissing_throws() {
        when(instanceService.selectOneByEntity(any())).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.terminate(INSTANCE_CODE));
    }

    @Test
    void rerun_instanceMissing_throws() {
        // resumeInstance：实例不存在时抛出（节点已 reset，实例状态无法回 RUNNING）
        when(mapper.selectOneByEntity(any())).thenReturn(node(NODE_CODE, "FAILED", 1));
        when(instanceService.selectOneByEntity(any())).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.rerun(rerunReq(null)));
    }

    private DagNodeInstance node(String nodeCode, String status, Integer attempt) {
        DagNodeInstance node = new DagNodeInstance();
        node.setId(1L);
        node.setInstanceCode(INSTANCE_CODE);
        node.setNodeCode(nodeCode);
        node.setHandler("h_" + nodeCode);
        node.setStatus(status);
        node.setAttempt(attempt);
        return node;
    }

    private DagInstance instance(String status) {
        DagInstance instance = new DagInstance();
        instance.setInstanceCode(INSTANCE_CODE);
        instance.setDagCode("d1");
        instance.setDagVersion(1);
        instance.setStatus(status);
        return instance;
    }

    private NodeInterveneReq req(Boolean clearParams) {
        NodeInterveneReq req = new NodeInterveneReq();
        req.setInstanceCode(INSTANCE_CODE);
        req.setNodeCode(NODE_CODE);
        req.setInputParamsJson("{\"k\":\"v\"}");
        req.setClearParams(clearParams);
        return req;
    }

    private NodeInterveneReq rerunReq(String inputParamsJson) {
        NodeInterveneReq req = new NodeInterveneReq();
        req.setInstanceCode(INSTANCE_CODE);
        req.setNodeCode(NODE_CODE);
        req.setInputParamsJson(inputParamsJson);
        return req;
    }

    private InstanceRerunFromReq rerunFromReq(String instanceParamsJson) {
        InstanceRerunFromReq req = new InstanceRerunFromReq();
        req.setInstanceCode(INSTANCE_CODE);
        req.setNodeCode("A");
        req.setInstanceParamsJson(instanceParamsJson);
        return req;
    }

    private EdgeDef edge(String from, String to) {
        EdgeDef edge = new EdgeDef();
        edge.setFromCode(from);
        edge.setEdgeCode(from + "->" + to);
        edge.setToCode(to);
        return edge;
    }

    /** 批量日志捕获（logBatch 参数为 List，捕获器需 unchecked 转型） */
    @SuppressWarnings("unchecked")
    private ArgumentCaptor<List<com.wkclz.micro.dag.bean.entity.DagExecutionLog>> logBatchCaptor() {
        return ArgumentCaptor.forClass((Class) List.class);
    }

    /** 批量方法 nodeCodes 参数捕获（List&lt;String&gt;，捕获器需 unchecked 转型） */
    @SuppressWarnings("unchecked")
    private ArgumentCaptor<List<String>> stringListCaptor() {
        return ArgumentCaptor.forClass((Class) List.class);
    }
}
