package com.wkclz.micro.dag.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.dag.bean.dto.DagDefModel;
import com.wkclz.micro.dag.bean.dto.EdgeDef;
import com.wkclz.micro.dag.bean.dto.NodeDef;
import com.wkclz.micro.dag.bean.entity.DagProcessVersion;
import com.wkclz.micro.dag.bean.entity.DagExecutionLog;
import com.wkclz.micro.dag.bean.entity.DagInstance;
import com.wkclz.micro.dag.bean.entity.DagNodeInstance;
import com.wkclz.micro.dag.bean.enums.EdgeType;
import com.wkclz.micro.dag.bean.enums.NodeType;
import com.wkclz.micro.dag.bean.req.InstancePageReq;
import com.wkclz.micro.dag.bean.req.LaunchReq;
import com.wkclz.micro.dag.bean.resp.InstanceDagViewResp;
import com.wkclz.micro.dag.bean.resp.InstanceResp;
import com.wkclz.micro.dag.cache.DagRedisPublisher;
import com.wkclz.micro.dag.mapper.DagInstanceMapper;
import com.wkclz.micro.dag.mapper.DagNodeInstanceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DagInstanceServiceTest {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private DagInstanceService service;
    private DagInstanceMapper mapper;
    private DagNodeInstanceMapper nodeInstanceMapper;
    private DagProcessVersionService versionService;
    private DagExecutionLogService executionLogService;
    private DagRedisPublisher publisher;

    @BeforeEach
    void setUp() {
        mapper = mock(DagInstanceMapper.class);
        nodeInstanceMapper = mock(DagNodeInstanceMapper.class);
        versionService = mock(DagProcessVersionService.class);
        executionLogService = mock(DagExecutionLogService.class);
        publisher = mock(DagRedisPublisher.class);
        service = new DagInstanceService();
        ReflectionTestUtils.setField(service, "versionService", versionService);
        ReflectionTestUtils.setField(service, "nodeInstanceMapper", nodeInstanceMapper);
        ReflectionTestUtils.setField(service, "executionLogService", executionLogService);
        ReflectionTestUtils.setField(service, "publisher", publisher);
        ReflectionTestUtils.setField(service, "mapper", mapper);

        DagProcessVersion def = new DagProcessVersion();
        def.setDagCode("d1");
        def.setDagVersion(3);
        def.setStatus("PUBLISHED");
        when(versionService.selectByEntity(any())).thenReturn(List.of(def));
        when(versionService.load("d1", 3)).thenReturn(defModel());
    }

    /** 组装 d1 v3 的内存定义：a --普通边--> b，a 带重试快照 */
    private DagDefModel defModel() {
        NodeDef a = new NodeDef();
        a.setCode("a");
        a.setName("a");
        a.setHandler("h1");
        a.setMaxRetry(2);
        a.setIntervalSec(30);
        a.setBackoff("FIXED");
        NodeDef b = new NodeDef();
        b.setCode("b");
        b.setName("b");
        b.setHandler("h1");
        EdgeDef ab = new EdgeDef();
        ab.setEdgeCode("a->b");
        ab.setFromCode("a");
        ab.setToCode("b");
        ab.setType(EdgeType.NORMAL.getCode());
        DagDefModel def = new DagDefModel();
        def.setDagCode("d1");
        def.setDagName("demo");
        def.setDagVersion(3);
        def.setNodes(List.of(a, b));
        def.setEdges(List.of(ab));
        return def;
    }

    private LaunchReq launchReq() {
        LaunchReq req = new LaunchReq();
        req.setDagCode("d1");
        req.setTraceCode("TRC-001");
        req.setParams(Map.of("sourceType", "api"));
        return req;
    }

    @Test
    void launch_createsInstanceAndNodes() {
        when(mapper.selectCountByEntity(any())).thenReturn(0L);

        service.launch(launchReq());

        ArgumentCaptor<DagInstance> insCap = ArgumentCaptor.forClass(DagInstance.class);
        verify(mapper).insert(insCap.capture());
        assertEquals("RUNNING", insCap.getValue().getStatus());
        assertEquals(3, insCap.getValue().getDagVersion());
        assertTrue(insCap.getValue().getInstanceCode().startsWith("INST"));

        ArgumentCaptor<List<DagNodeInstance>> nodeCap = ArgumentCaptor.captor();
        verify(nodeInstanceMapper).insertBatch(nodeCap.capture());
        List<DagNodeInstance> nodes = nodeCap.getValue();
        assertEquals(2, nodes.size());
        DagNodeInstance a = nodes.get(0);
        assertEquals("PENDING", a.getStatus());
        assertEquals(2, a.getMaxRetry());
        assertEquals(0, a.getCleanupFlag());
        // 节点实例的实例编码与实例一致
        assertEquals(a.getInstanceCode(), nodes.get(1).getInstanceCode());
    }

    @Test
    void launch_duplicateTraceCode_throws() {
        when(mapper.selectCountByEntity(any())).thenReturn(1L);
        assertThrows(ValidationException.class, () -> service.launch(launchReq()));
    }

    @Test
    void launch_publishesWakeupAfterCommit() {
        when(mapper.selectCountByEntity(any())).thenReturn(0L);
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.launch(launchReq());
            // 提交前不发布，afterCommit 回调后发布
            verify(publisher, never()).wakeUp();
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }
            verify(publisher).wakeUp();
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void launch_wakeupPublishFailed_doesNotThrow() {
        when(mapper.selectCountByEntity(any())).thenReturn(0L);
        doThrow(new RuntimeException("redis down")).when(publisher).wakeUp();

        assertDoesNotThrow(() -> service.launch(launchReq()));
        verify(publisher).wakeUp();
    }

    @Test
    void launch_branchNode_snapshotsConditionEdgesIntoInput() {
        when(mapper.selectCountByEntity(any())).thenReturn(0L);
        when(versionService.load("d1", 3)).thenReturn(branchDefModel());
        LaunchReq req = launchReq();
        // 实例参数携带与分支目标同名的 key，验证不可覆盖 branches 系统键
        req.setParams(Map.of("sourceType", "api", "x", "override"));

        service.launch(req);

        ArgumentCaptor<List<DagNodeInstance>> nodeCap = ArgumentCaptor.captor();
        verify(nodeInstanceMapper).insertBatch(nodeCap.capture());
        DagNodeInstance br = nodeCap.getValue().stream()
            .filter(n -> "br".equals(n.getNodeCode())).findFirst().orElseThrow();
        Map<String, Object> input = parseMap(br.getInputParamsJson());
        // BRANCH 出边条件按 toCode 快照进输入参数
        assertEquals("${ctx.sourceType} == 'x'", input.get("x"));
        assertEquals("${ctx.sourceType} == 'y'", input.get("y"));
        assertEquals("api", input.get("sourceType"));
        // 非 BRANCH 节点不携带分支快照，实例参数保持原样
        DagNodeInstance x = nodeCap.getValue().stream()
            .filter(n -> "x".equals(n.getNodeCode())).findFirst().orElseThrow();
        assertEquals("override", parseMap(x.getInputParamsJson()).get("x"));
    }

    /** 组装 d1 v3 的分支定义：br --条件边--> x / y */
    private DagDefModel branchDefModel() {
        NodeDef br = new NodeDef();
        br.setCode("br");
        br.setName("br");
        br.setNodeType(NodeType.BRANCH.getCode());
        NodeDef x = new NodeDef();
        x.setCode("x");
        x.setName("x");
        x.setHandler("h1");
        NodeDef y = new NodeDef();
        y.setCode("y");
        y.setName("y");
        y.setHandler("h1");
        EdgeDef ex = new EdgeDef();
        ex.setEdgeCode("br->x");
        ex.setFromCode("br");
        ex.setToCode("x");
        ex.setType(EdgeType.CONDITION.getCode());
        ex.setWhenExpr("${ctx.sourceType} == 'x'");
        EdgeDef ey = new EdgeDef();
        ey.setEdgeCode("br->y");
        ey.setFromCode("br");
        ey.setToCode("y");
        ey.setType(EdgeType.CONDITION.getCode());
        ey.setWhenExpr("${ctx.sourceType} == 'y'");
        DagDefModel def = new DagDefModel();
        def.setDagCode("d1");
        def.setDagVersion(3);
        def.setNodes(List.of(br, x, y));
        def.setEdges(List.of(ex, ey));
        return def;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseMap(String json) {
        return OBJECT_MAPPER.readValue(json, Map.class);
    }

    @Test
    void launch_timerNode_snapshotsUpstreamsIntoInput() {
        when(mapper.selectCountByEntity(any())).thenReturn(0L);
        when(versionService.load("d1", 3)).thenReturn(timerDefModel());
        LaunchReq req = launchReq();
        // 实例参数携带与快照键同名的 key，验证不可覆盖 upstreams 系统键
        req.setParams(Map.of("sourceType", "api", "upstreams", "override"));

        service.launch(req);

        ArgumentCaptor<List<DagNodeInstance>> nodeCap = ArgumentCaptor.captor();
        verify(nodeInstanceMapper).insertBatch(nodeCap.capture());
        DagNodeInstance t = nodeCap.getValue().stream()
            .filter(n -> "t".equals(n.getNodeCode())).findFirst().orElseThrow();
        Map<String, Object> input = parseMap(t.getInputParamsJson());
        // 入边 fromCode（NORMAL+CONDITION）去重快照，实例参数不可覆盖
        assertEquals(List.of("a", "b"), input.get("upstreams"));
        assertEquals("api", input.get("sourceType"));
        // 非 timer 节点不写入 upstreams 快照（该键仅来自实例参数透传，保持原值）
        DagNodeInstance a = nodeCap.getValue().stream()
            .filter(n -> "a".equals(n.getNodeCode())).findFirst().orElseThrow();
        assertEquals("override", parseMap(a.getInputParamsJson()).get("upstreams"));
    }

    /** 组装 d1 v3 的定时器定义：a --普通边--> t 与 a --条件边--> t（重复上游验证去重）、b --条件边--> t */
    private DagDefModel timerDefModel() {
        NodeDef a = new NodeDef();
        a.setCode("a");
        a.setName("a");
        a.setHandler("h1");
        NodeDef b = new NodeDef();
        b.setCode("b");
        b.setName("b");
        b.setHandler("h1");
        NodeDef t = new NodeDef();
        t.setCode("t");
        t.setName("t");
        t.setHandler("system-timer");
        EdgeDef at = new EdgeDef();
        at.setEdgeCode("a->t");
        at.setFromCode("a");
        at.setToCode("t");
        at.setType(EdgeType.NORMAL.getCode());
        EdgeDef at2 = new EdgeDef();
        at2.setEdgeCode("a->t-cond");
        at2.setFromCode("a");
        at2.setToCode("t");
        at2.setType(EdgeType.CONDITION.getCode());
        EdgeDef bt = new EdgeDef();
        bt.setEdgeCode("b->t");
        bt.setFromCode("b");
        bt.setToCode("t");
        bt.setType(EdgeType.CONDITION.getCode());
        bt.setWhenExpr("${ctx.sourceType} == 'x'");
        DagDefModel def = new DagDefModel();
        def.setDagCode("d1");
        def.setDagVersion(3);
        def.setNodes(List.of(a, b, t));
        def.setEdges(List.of(at, at2, bt));
        return def;
    }

    @Test
    void launch_noPublishedDefinition_throws() {
        when(mapper.selectCountByEntity(any())).thenReturn(0L);
        when(versionService.selectByEntity(any())).thenReturn(List.of());
        assertThrows(ValidationException.class, () -> service.launch(launchReq()));
    }

    @Test
    void page_mapsToResp() {
        when(mapper.selectCountByCondition(any())).thenReturn(1L);
        DagInstance inst = new DagInstance();
        inst.setInstanceCode("INST001");
        inst.setDagCode("d1");
        inst.setDagVersion(3);
        inst.setStatus("RUNNING");
        when(mapper.selectByConditionWithLimit(any())).thenReturn(List.of(inst));

        InstancePageReq req = new InstancePageReq();
        req.setStatus("RUNNING");
        PageData<InstanceResp> result = service.page(req);

        assertEquals(1, result.getRecords().size());
        assertEquals("INST001", result.getRecords().get(0).getInstanceCode());
        assertEquals("d1", result.getRecords().get(0).getDagCode());
        assertEquals(1L, result.getTotal());
    }

    @Test
    void page_empty_skipsLimitQuery() {
        when(mapper.selectCountByCondition(any())).thenReturn(0L);

        PageData<InstanceResp> result = service.page(new InstancePageReq());

        assertTrue(result.getRecords().isEmpty());
        assertEquals(0L, result.getTotal());
        verify(mapper, never()).selectByConditionWithLimit(any());
    }

    @Test
    void page_timeRangeFilterPassedThrough() {
        when(mapper.selectCountByCondition(any())).thenReturn(0L);
        InstancePageReq req = new InstancePageReq();
        req.setStatus("FAILED");
        req.setCreateTimeBegin("2026-12-26 00:00:00");
        req.setCreateTimeEnd("2026-12-27 00:00:00");

        service.page(req);

        ArgumentCaptor<InstancePageReq> captor = ArgumentCaptor.forClass(InstancePageReq.class);
        verify(mapper).selectCountByCondition(captor.capture());
        assertEquals("FAILED", captor.getValue().getStatus());
        assertEquals("2026-12-26 00:00:00", captor.getValue().getCreateTimeBegin());
        assertEquals("2026-12-27 00:00:00", captor.getValue().getCreateTimeEnd());
        // init 已计算分页偏移量，limit 查询可直接使用
        assertEquals(0L, captor.getValue().getOffset());
        assertEquals(10L, captor.getValue().getSize());
    }

    @Test
    void detail_assemblesDagView() {
        DagInstance inst = new DagInstance();
        inst.setInstanceCode("INST001");
        inst.setDagCode("d1");
        inst.setDagVersion(3);
        inst.setStatus("RUNNING");
        inst.setContextJson("{\"t\":\"api\"}");
        when(mapper.selectOneByEntity(any())).thenReturn(inst);

        DagDefModel def = new DagDefModel();
        NodeDef na = new NodeDef();
        na.setCode("a");
        na.setPosX(10);
        na.setPosY(20);
        def.setNodes(List.of(na));
        EdgeDef e = new EdgeDef();
        e.setFromCode("a");
        e.setToCode("b");
        def.setEdges(List.of(e));
        when(versionService.load("d1", 3)).thenReturn(def);

        DagNodeInstance nodeA = new DagNodeInstance();
        nodeA.setInstanceCode("INST001");
        nodeA.setNodeCode("a");
        nodeA.setStatus("RUNNING");
        nodeA.setOutputJson("{\"rows\":1}");
        when(nodeInstanceMapper.listByInstanceCode("INST001")).thenReturn(List.of(nodeA));

        InstanceDagViewResp view = service.detail("INST001");

        assertEquals("INST001", view.getInstance().getInstanceCode());
        assertEquals(1, view.getNodes().size());
        assertEquals("RUNNING", view.getNodes().get(0).getStatus());
        assertEquals(Integer.valueOf(10), view.getNodes().get(0).getPosX());
        assertEquals(Integer.valueOf(20), view.getNodes().get(0).getPosY());
        assertEquals("b", view.getEdges().get(0).getToCode());
        assertEquals(1, view.getNodeOutputs().get("a").get("rows"));
        assertEquals("api", view.getCtx().get("t"));
    }

    @Test
    void detail_notExist_throws() {
        when(mapper.selectOneByEntity(any())).thenReturn(null);
        assertThrows(ValidationException.class, () -> service.detail("INST404"));
    }

    // ---------- launch 校验与参数快照 ----------

    @Test
    void launch_blankDagCode_throws() {
        LaunchReq req = new LaunchReq();
        req.setDagCode(" ");
        ValidationException e = assertThrows(ValidationException.class, () -> service.launch(req));
        assertEquals("dagCode 不能为空", e.getMessage());
    }

    @Test
    void launch_definitionWithoutNodes_throws() {
        when(mapper.selectCountByEntity(any())).thenReturn(0L);
        DagDefModel empty = new DagDefModel();
        empty.setDagCode("d1");
        empty.setDagVersion(3);
        empty.setNodes(List.of());
        when(versionService.load("d1", 3)).thenReturn(empty);

        ValidationException e = assertThrows(ValidationException.class, () -> service.launch(launchReq()));
        assertEquals("定义无节点: d1", e.getMessage());
    }

    @Test
    void launch_nodeParams_mergedIntoInputParams() {
        when(mapper.selectCountByEntity(any())).thenReturn(0L);
        // 节点定义携带 params 快照：与实例参数合并，实例参数可覆盖节点参数
        NodeDef a = new NodeDef();
        a.setCode("a");
        a.setName("a");
        a.setHandler("h1");
        a.setParams(new java.util.HashMap<>(Map.of("k", "node", "only", "node")));
        NodeDef bDef = new NodeDef();
        bDef.setCode("b");
        bDef.setName("b");
        bDef.setHandler("h1");
        DagDefModel def = defModel();
        def.setNodes(List.of(a, bDef));
        when(versionService.load("d1", 3)).thenReturn(def);
        LaunchReq req = launchReq();
        req.setParams(Map.of("k", "instance"));

        service.launch(req);

        ArgumentCaptor<List<DagNodeInstance>> nodeCap = ArgumentCaptor.captor();
        verify(nodeInstanceMapper).insertBatch(nodeCap.capture());
        Map<String, Object> input = parseMap(nodeCap.getValue().get(0).getInputParamsJson());
        assertEquals("instance", input.get("k"));
        assertEquals("node", input.get("only"));
    }

    // ---------- 实例详情：最后一次执行耗时 ----------

    @Test
    void detail_lastCostMs_computedFromLogs() {
        // a: CLAIM→SUCCESS 结算耗时；b: RUNNING 未结 CLAIM 持续计时；c: attempt null 跳过；d: 未领取跳过
        DagInstance inst = new DagInstance();
        inst.setInstanceCode("INST001");
        inst.setDagCode("d1");
        inst.setDagVersion(3);
        inst.setStatus("RUNNING");
        when(mapper.selectOneByEntity(any())).thenReturn(inst);

        DagDefModel def = new DagDefModel();
        NodeDef na = new NodeDef();
        na.setCode("a");
        NodeDef nb = new NodeDef();
        nb.setCode("b");
        NodeDef nc = new NodeDef();
        nc.setCode("c");
        NodeDef nd = new NodeDef();
        nd.setCode("d");
        def.setNodes(List.of(na, nb, nc, nd));
        def.setEdges(List.of());
        when(versionService.load("d1", 3)).thenReturn(def);

        java.time.LocalDateTime base = java.time.LocalDateTime.now();
        DagNodeInstance a = nodeInstance("a", "SUCCESS", 1);
        DagNodeInstance b = nodeInstance("b", "RUNNING", 2);
        DagNodeInstance c = nodeInstance("c", "RUNNING", null);
        DagNodeInstance d = nodeInstance("d", "PENDING", 5);
        when(nodeInstanceMapper.listByInstanceCode("INST001")).thenReturn(List.of(a, b, c, d));

        DagExecutionLog nullNode = log(null, 1, "CLAIM", base);
        DagExecutionLog nullAttempt = log("a", null, "CLAIM", base);
        DagExecutionLog nullTime = log("a", 1, "FAIL", null);
        DagExecutionLog aClaim = log("a", 1, "CLAIM", base.minusNanos(100_000_000L));
        DagExecutionLog aSuccess = log("a", 1, "SUCCESS", base);
        DagExecutionLog bClaim = log("b", 2, "CLAIM", base.minusSeconds(1));
        DagExecutionLog ghostTerminal = log("a", 9, "FAIL", base);
        DagExecutionLog otherAttemptClaim = log("b", 7, "CLAIM", base);
        when(executionLogService.listByInstance("INST001"))
            .thenReturn(List.of(nullNode, nullAttempt, nullTime, aClaim, aSuccess, bClaim, ghostTerminal, otherAttemptClaim));

        InstanceDagViewResp view = service.detail("INST001");

        java.util.Map<String, Long> costByNode = new java.util.HashMap<>();
        view.getNodes().forEach(n -> costByNode.put(n.getNodeCode(), n.getLastCostMs()));
        assertTrue(costByNode.get("a") >= 100);
        assertTrue(costByNode.get("a") < 5000);
        assertTrue(costByNode.get("b") >= 1000);
        // c attempt null、d 无 CLAIM 记录：不计耗时
        assertTrue(costByNode.get("c") == null);
        assertTrue(costByNode.get("d") == null);
    }

    private DagNodeInstance nodeInstance(String code, String status, Integer attempt) {
        DagNodeInstance n = new DagNodeInstance();
        n.setInstanceCode("INST001");
        n.setNodeCode(code);
        n.setStatus(status);
        n.setAttempt(attempt);
        return n;
    }

    private DagExecutionLog log(String nodeCode, Integer attempt, String event, java.time.LocalDateTime time) {
        DagExecutionLog l = new DagExecutionLog();
        l.setInstanceCode("INST001");
        l.setNodeCode(nodeCode);
        l.setAttempt(attempt);
        l.setEvent(event);
        l.setCreateTime(time);
        return l;
    }
}
