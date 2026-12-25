package com.wkclz.micro.dag.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.dag.api.NodeContext;
import com.wkclz.micro.dag.api.NodeHandler;
import com.wkclz.micro.dag.api.NodeHandlerRegistry;
import com.wkclz.micro.dag.api.NodeResult;
import com.wkclz.micro.dag.bean.dto.EdgeDef;
import com.wkclz.micro.dag.bean.dto.NodeDef;
import com.wkclz.micro.dag.bean.entity.DagProcess;
import com.wkclz.micro.dag.bean.entity.DagProcessVersion;
import com.wkclz.micro.dag.bean.entity.DagEdge;
import com.wkclz.micro.dag.bean.entity.DagNode;
import com.wkclz.micro.dag.bean.enums.NodeType;
import com.wkclz.micro.dag.bean.enums.ProcessStatus;
import com.wkclz.micro.dag.bean.req.ProcessVersionCreateReq;
import com.wkclz.micro.dag.bean.req.ProcessVersionUpdateReq;
import com.wkclz.micro.dag.config.DagProperties;
import com.wkclz.micro.dag.core.DagValidator;
import com.wkclz.micro.dag.mapper.DagProcessVersionMapper;
import com.wkclz.micro.dag.mapper.DagProcessMapper;
import com.wkclz.micro.dag.mapper.DagEdgeMapper;
import com.wkclz.micro.dag.mapper.DagNodeMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DagProcessVersionServiceTest {

    private DagProcessVersionService service;
    private DagProcessVersionMapper mapper;
    private DagProcessMapper processMapper;
    private DagNodeMapper nodeMapper;
    private DagEdgeMapper edgeMapper;
    private NodeHandlerRegistry registry;
    private com.wkclz.micro.dag.cache.DagRedisPublisher publisher;
    private DagProperties properties;

    @BeforeEach
    void setUp() {
        mapper = mock(DagProcessVersionMapper.class);
        processMapper = mock(DagProcessMapper.class);
        nodeMapper = mock(DagNodeMapper.class);
        edgeMapper = mock(DagEdgeMapper.class);
        registry = mock(NodeHandlerRegistry.class);
        publisher = mock(com.wkclz.micro.dag.cache.DagRedisPublisher.class);
        // 含系统 handler（system-start/system-end 永久注册，特殊节点带 handler 时需已注册）
        when(registry.codes()).thenReturn(Set.of("h1", "system-start", "system-end"));
        // 规则 9 按 handler.paramSchema 校验 params：占位 handler 无 schema，保证既有用例不被参数校验拦截
        when(registry.get(any(String.class))).thenAnswer(inv -> new NodeHandler() {
            @Override
            public String nodeCode() { return String.valueOf(inv.getArgument(0)); }
            @Override
            public NodeResult execute(NodeContext ctx) { return NodeResult.ok(Map.of()); }
        });
        service = new DagProcessVersionService();
        ReflectionTestUtils.setField(service, "validator", new DagValidator());
        ReflectionTestUtils.setField(service, "registry", registry);
        ReflectionTestUtils.setField(service, "nodeMapper", nodeMapper);
        ReflectionTestUtils.setField(service, "edgeMapper", edgeMapper);
        ReflectionTestUtils.setField(service, "processMapper", processMapper);
        ReflectionTestUtils.setField(service, "publisher", publisher);
        ReflectionTestUtils.setField(service, "mapper", mapper);
        properties = new DagProperties();
        ReflectionTestUtils.setField(service, "properties", properties);
    }

    private DagProcessVersion version() {
        DagProcessVersion d = new DagProcessVersion();
        d.setId(1L);
        d.setDagCode("d1");
        d.setDagVersion(0);
        d.setStatus("DRAFT");
        return d;
    }

    private DagProcess process() {
        DagProcess p = new DagProcess();
        p.setDagCode("d1");
        p.setDagName("旧名");
        return p;
    }

    private DagNode nodeRow(String code, String nodeType, String handler) {
        DagNode row = new DagNode();
        row.setDagCode("d1");
        row.setDagVersion(0);
        row.setNodeCode(code);
        row.setNodeName(code);
        row.setNodeType(nodeType);
        row.setHandler(handler);
        return row;
    }

    private DagEdge edgeRow(String from, String to) {
        DagEdge e = new DagEdge();
        e.setDagCode("d1");
        e.setDagVersion(0);
        e.setEdgeCode(from + "->" + to);
        e.setFromCode(from);
        e.setToCode(to);
        return e;
    }

    private NodeDef node(String code, String nodeType, String handler) {
        NodeDef n = new NodeDef();
        n.setCode(code);
        n.setName(code);
        n.setNodeType(nodeType);
        n.setHandler(handler);
        return n;
    }

    private EdgeDef edge(String from, String to) {
        EdgeDef e = new EdgeDef();
        e.setFromCode(from);
        e.setToCode(to);
        return e;
    }

    private ProcessVersionCreateReq createReq(String dagCode, String dagName) {
        ProcessVersionCreateReq req = new ProcessVersionCreateReq();
        req.setDagCode(dagCode);
        req.setDagName(dagName);
        // 定义需满足入口/汇点约束：唯一 START 入口、唯一 END 汇点
        req.setNodes(List.of(node("start", NodeType.START.getCode(), null), node("n1", null, "h1"),
            node("end", NodeType.END.getCode(), null)));
        req.setEdges(List.of(edge("start", "n1"), edge("n1", "end")));
        return req;
    }

    @Test
    void publish_notDraft_throws() {
        DagProcessVersion d = version();
        d.setStatus("PUBLISHED");
        when(mapper.selectById(1L)).thenReturn(d);
        assertThrows(ValidationException.class, () -> service.publish(1L));
    }

    @Test
    void publish_success_versionIncrement() {
        DagProcessVersion d = version();
        when(mapper.selectById(1L)).thenReturn(d);
        // 版本行乐观锁更新成功（占位翻转状态）
        when(mapper.updateById(any(DagProcessVersion.class))).thenReturn(1);
        when(mapper.selectOneByEntity(any())).thenReturn(d);
        // publish 顺序：load 读旧版本行 → 删除旧版本行（收集 id）→ 版本提升后重建先删新版本行（新版本无行，返回空跳过删除）
        List<DagNode> oldNodeRows = List.of(
            nodeRow("start", NodeType.START.getCode(), null), nodeRow("a", null, "h1"),
            nodeRow("end", NodeType.END.getCode(), null));
        List<DagEdge> oldEdgeRows = List.of(edgeRow("start", "a"), edgeRow("a", "end"));
        when(nodeMapper.selectByEntity(any())).thenReturn(oldNodeRows, oldNodeRows, List.of());
        when(edgeMapper.selectByEntity(any())).thenReturn(oldEdgeRows, oldEdgeRows, List.of());
        DagProcessVersion existing = new DagProcessVersion();
        existing.setDagVersion(1);
        existing.setStatus("PUBLISHED");
        when(mapper.selectByEntity(any())).thenReturn(List.of(existing));

        Integer v = service.publish(1L);

        assertEquals(2, v);
        assertEquals("PUBLISHED", d.getStatus());
        // 发布成功广播触发器刷新（事件驱动重建触发状态）
        verify(publisher).publishTriggerRefresh(d.getDagCode());
        // 旧版本节点/边行按 id 批量逻辑删除；新行随发布版本 insertBatch 重挂（新版本可 load，否则发布后设计详情报"版本无节点"）
        verify(nodeMapper).deleteByIds(anyList());
        verify(edgeMapper).deleteByIds(anyList());
        ArgumentCaptor<List<DagNode>> nodeCaptor = ArgumentCaptor.captor();
        verify(nodeMapper).insertBatch(nodeCaptor.capture());
        for (DagNode row : nodeCaptor.getValue()) {
            assertEquals(2, row.getDagVersion());
        }
    }

    @Test
    void publish_broadcastFails_stillPublished() {
        // 广播失败（如 Redis 不可达）不回滚发布，由触发器兜底校对兜底
        org.mockito.Mockito.doThrow(new RuntimeException("redis down"))
            .when(publisher).publishTriggerRefresh(org.mockito.ArgumentMatchers.anyString());
        DagProcessVersion d = version();
        when(mapper.selectById(1L)).thenReturn(d);
        when(mapper.updateById(any(DagProcessVersion.class))).thenReturn(1);
        when(mapper.selectOneByEntity(any())).thenReturn(d);
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of(
            nodeRow("start", NodeType.START.getCode(), null), nodeRow("a", null, "h1"),
            nodeRow("end", NodeType.END.getCode(), null)));
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of(edgeRow("start", "a"), edgeRow("a", "end")));
        when(mapper.selectByEntity(any())).thenReturn(List.of());

        Integer v = service.publish(1L);

        assertEquals(1, v);
        assertEquals("PUBLISHED", d.getStatus());
    }

    @Test
    void publish_firstVersion() {
        // 存量 v0 草稿、无已发布版本 → 发布为 v1（v0 兼容路径 + 首发语义）
        DagProcessVersion d = version();
        when(mapper.selectById(1L)).thenReturn(d);
        when(mapper.updateById(any(DagProcessVersion.class))).thenReturn(1);
        when(mapper.selectOneByEntity(any())).thenReturn(d);
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of(
            nodeRow("start", NodeType.START.getCode(), null), nodeRow("a", null, "h1"),
            nodeRow("end", NodeType.END.getCode(), null)));
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of(edgeRow("start", "a"), edgeRow("a", "end")));
        when(mapper.selectByEntity(any())).thenReturn(List.of());

        Integer v = service.publish(1L);

        assertEquals(1, v);
        // 节点行随发布版本 insertBatch 重挂
        ArgumentCaptor<List<DagNode>> nodeCaptor = ArgumentCaptor.captor();
        verify(nodeMapper).insertBatch(nodeCaptor.capture());
        for (DagNode row : nodeCaptor.getValue()) {
            assertEquals(1, row.getDagVersion());
        }
    }

    @Test
    void createDraftOk() {
        when(processMapper.selectOneByEntity(any())).thenReturn(process());
        // insert 回填 id（BaseService.insert 依赖 mapper.insert，mock 场景需手动回填）
        when(mapper.insert(any(DagProcessVersion.class))).thenAnswer(inv -> {
            DagProcessVersion v = inv.getArgument(0);
            v.setId(200L);
            return 1;
        });
        // rebuildNodesAndEdges 先删后插：删除前的查询返回空列表
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of());
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of());
        // 无已发布版本 → 首发草稿版本号为 1
        when(mapper.selectByEntity(any())).thenReturn(List.of());

        Long id = service.createDraft(createReq("d1", "新名"));

        assertNotNull(id);
        ArgumentCaptor<DagProcessVersion> cap = ArgumentCaptor.forClass(DagProcessVersion.class);
        verify(mapper).insert(cap.capture());
        assertEquals(1, cap.getValue().getDagVersion());
        assertEquals(ProcessStatus.DRAFT.name(), cap.getValue().getStatus());
        // 名称同步主表
        ArgumentCaptor<DagProcess> pCap = ArgumentCaptor.forClass(DagProcess.class);
        verify(processMapper).updateById(pCap.capture());
        assertEquals("新名", pCap.getValue().getDagName());
        // 无旧行：跳过批量删除；3 节点一条 insertBatch
        verify(nodeMapper, never()).deleteByIds(anyList());
        ArgumentCaptor<List<DagNode>> nodeCap = ArgumentCaptor.captor();
        verify(nodeMapper).insertBatch(nodeCap.capture());
        assertEquals(3, nodeCap.getValue().size());
    }

    @Test
    void createDraft_afterPublished() {
        when(processMapper.selectOneByEntity(any())).thenReturn(process());
        when(mapper.insert(any(DagProcessVersion.class))).thenAnswer(inv -> {
            DagProcessVersion v = inv.getArgument(0);
            v.setId(201L);
            return 1;
        });
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of());
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of());
        // 已存在发布版本 v2 → 新草稿版本号为 3
        DagProcessVersion published = new DagProcessVersion();
        published.setDagCode("d1");
        published.setDagVersion(2);
        published.setStatus(ProcessStatus.PUBLISHED.name());
        when(mapper.selectByEntity(any())).thenReturn(List.of(published));

        service.createDraft(createReq("d1", "新名"));

        ArgumentCaptor<DagProcessVersion> cap = ArgumentCaptor.forClass(DagProcessVersion.class);
        verify(mapper).insert(cap.capture());
        assertEquals(3, cap.getValue().getDagVersion());
        assertEquals(ProcessStatus.DRAFT.name(), cap.getValue().getStatus());
    }

    @Test
    void createDraftDuplicateBlocked() {
        when(processMapper.selectOneByEntity(any())).thenReturn(process());
        when(mapper.insert(any(DagProcessVersion.class)))
            .thenThrow(new DuplicateKeyException("uk_code_version"));

        ValidationException e = assertThrows(ValidationException.class,
            () -> service.createDraft(createReq("d1", "名")));
        assertTrue(e.getMessage().contains("已有编辑中草稿"));
    }

    @Test
    void createDraftProcessMissing() {
        when(processMapper.selectOneByEntity(any())).thenReturn(null);

        ValidationException e = assertThrows(ValidationException.class,
            () -> service.createDraft(createReq("dag_none", "名")));
        assertTrue(e.getMessage().contains("流程不存在"));
    }

    @Test
    void updateDraftRejectsPublished() {
        DagProcessVersion v = version();
        v.setId(9L);
        v.setDagVersion(2);
        v.setStatus(ProcessStatus.PUBLISHED.name());
        when(mapper.selectById(9L)).thenReturn(v);

        ProcessVersionUpdateReq req = new ProcessVersionUpdateReq();
        req.setId(9L);
        req.setDagName("名");
        req.setNodes(List.of(node("start", NodeType.START.getCode(), null), node("n1", null, "h1"),
            node("end", NodeType.END.getCode(), null)));
        req.setEdges(List.of(edge("start", "n1"), edge("n1", "end")));

        ValidationException e = assertThrows(ValidationException.class, () -> service.updateDraft(req));
        assertTrue(e.getMessage().contains("仅 DRAFT 版本可修改"));
    }

    // ---------- load ----------

    @Test
    void load_notExist_throws() {
        when(mapper.selectOneByEntity(any())).thenReturn(null);
        ValidationException e = assertThrows(ValidationException.class, () -> service.load("d1", 1));
        assertTrue(e.getMessage().contains("版本不存在"));
    }

    @Test
    void load_noNodes_throws() {
        when(mapper.selectOneByEntity(any())).thenReturn(version());
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of());
        ValidationException e = assertThrows(ValidationException.class, () -> service.load("d1", 0));
        assertTrue(e.getMessage().contains("版本无节点"));
    }

    @Test
    void load_edgesNull_processMissing_tolerates() {
        // 边行缺失 → 空边集；主表流程缺失 → 名称置 null
        when(mapper.selectOneByEntity(any())).thenReturn(version());
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of(nodeRow("start", NodeType.START.getCode(), null),
            nodeRow("end", NodeType.END.getCode(), null)));
        when(edgeMapper.selectByEntity(any())).thenReturn(null);
        when(processMapper.selectOneByEntity(any())).thenReturn(null);

        com.wkclz.micro.dag.bean.dto.DagDefModel def = service.load("d1", 0);

        assertEquals(List.of(), def.getEdges());
        assertEquals(null, def.getDagName());
        assertEquals(2, def.getNodes().size());
    }

    // ---------- load 定义缓存 ----------

    private void stubLoadDefault() {
        when(mapper.selectOneByEntity(any())).thenReturn(version());
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of(nodeRow("start", NodeType.START.getCode(), null),
            nodeRow("end", NodeType.END.getCode(), null)));
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of());
        when(processMapper.selectOneByEntity(any())).thenReturn(process());
    }

    @Test
    void load_cacheHit_withinTtl() {
        // TTL 内重复 load 命中缓存：版本/节点/边/主表查询各只执行一次
        properties.setDefCacheTtlMs(30000);
        stubLoadDefault();

        service.load("d1", 0);
        service.load("d1", 0);

        verify(mapper, times(1)).selectOneByEntity(any());
        verify(nodeMapper, times(1)).selectByEntity(any());
        verify(edgeMapper, times(1)).selectByEntity(any());
        verify(processMapper, times(1)).selectOneByEntity(any());
    }

    @Test
    void load_cacheEvicted_afterUpdateDraft() {
        // 保存草稿重建节点/边行后该 dagCode 缓存失效：再次 load 重新回源
        properties.setDefCacheTtlMs(30000);
        stubLoadDefault();

        service.load("d1", 0);
        when(mapper.selectById(1L)).thenReturn(version());
        when(mapper.updateById(any(DagProcessVersion.class))).thenReturn(1);
        service.updateDraft(updateReq(1L, "旧名"));
        service.load("d1", 0);

        verify(mapper, times(2)).selectOneByEntity(any());
    }

    @Test
    void load_cacheExpired_reloads() throws InterruptedException {
        // TTL 过期后惰性失效：重新回源加载
        properties.setDefCacheTtlMs(20);
        stubLoadDefault();

        service.load("d1", 0);
        Thread.sleep(80);
        service.load("d1", 0);

        verify(mapper, times(2)).selectOneByEntity(any());
    }

    @Test
    void load_cacheDisabled_directQuery() {
        // ttl<=0 关闭缓存：每次 load 直查
        properties.setDefCacheTtlMs(0);
        stubLoadDefault();

        service.load("d1", 0);
        service.load("d1", 0);

        verify(mapper, times(2)).selectOneByEntity(any());
        verify(nodeMapper, times(2)).selectByEntity(any());
    }

    // ---------- createDraft 校验 ----------

    @Test
    void createDraft_blankDagCode_throws() {
        ValidationException e = assertThrows(ValidationException.class,
            () -> service.createDraft(createReq(null, "名")));
        assertTrue(e.getMessage().contains("dagCode 不能为空"));
    }

    @Test
    void createDraft_blankDagName_throws() {
        ValidationException e = assertThrows(ValidationException.class,
            () -> service.createDraft(createReq("d1", " ")));
        assertTrue(e.getMessage().contains("dagName 不能为空"));
    }

    @Test
    void createDraft_invalidDefinition_throws() {
        when(processMapper.selectOneByEntity(any())).thenReturn(process());
        ProcessVersionCreateReq req = createReq("d1", "名");
        req.setNodes(List.of());
        req.setEdges(List.of());

        ValidationException e = assertThrows(ValidationException.class, () -> service.createDraft(req));
        assertTrue(e.getMessage().contains("定义校验失败"));
    }

    // ---------- updateDraft ----------

    private ProcessVersionUpdateReq updateReq(Long id, String dagName) {
        ProcessVersionUpdateReq req = new ProcessVersionUpdateReq();
        req.setId(id);
        req.setDagName(dagName);
        req.setNodes(List.of(node("start", NodeType.START.getCode(), null), node("n1", null, "h1"),
            node("end", NodeType.END.getCode(), null)));
        req.setEdges(List.of(edge("start", "n1"), edge("n1", "end")));
        return req;
    }

    @Test
    void updateDraft_idNull_throws() {
        ValidationException e = assertThrows(ValidationException.class,
            () -> service.updateDraft(updateReq(null, "名")));
        assertTrue(e.getMessage().contains("id 不能为空"));
    }

    @Test
    void updateDraft_versionMissing_throws() {
        when(mapper.selectById(404L)).thenReturn(null);
        ValidationException e = assertThrows(ValidationException.class,
            () -> service.updateDraft(updateReq(404L, "名")));
        assertTrue(e.getMessage().contains("版本不存在"));
    }

    @Test
    void updateDraft_success_rebuildsAndSyncsName() {
        when(mapper.selectById(9L)).thenReturn(version());
        // 入口乐观锁占位成功（并发防御 touch）
        when(mapper.updateById(any(DagProcessVersion.class))).thenReturn(1);
        when(processMapper.selectOneByEntity(any())).thenReturn(process());
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of());
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of());

        Long id = service.updateDraft(updateReq(9L, "新名"));

        assertEquals(1L, id);
        verify(processMapper).updateById(any(DagProcess.class));
        // 无旧行：跳过批量删除；3 节点 2 边各一条 insertBatch
        verify(nodeMapper, never()).deleteByIds(anyList());
        verify(edgeMapper, never()).deleteByIds(anyList());
        ArgumentCaptor<List<DagNode>> nodeCap = ArgumentCaptor.captor();
        verify(nodeMapper).insertBatch(nodeCap.capture());
        assertEquals(3, nodeCap.getValue().size());
        ArgumentCaptor<List<DagEdge>> edgeCap = ArgumentCaptor.captor();
        verify(edgeMapper).insertBatch(edgeCap.capture());
        assertEquals(2, edgeCap.getValue().size());
    }

    @Test
    void updateDraft_optimisticLockFails_throws() {
        // 并发保存：入口乐观锁占位 0 行 → 显式拒绝，不得进入先删后插（否则撞 uk_def_node）
        when(mapper.selectById(9L)).thenReturn(version());
        when(mapper.updateById(any(DagProcessVersion.class))).thenReturn(0);

        ValidationException e = assertThrows(ValidationException.class,
            () -> service.updateDraft(updateReq(9L, "名")));
        assertTrue(e.getMessage().contains("草稿正在被其他操作处理"));
        verify(nodeMapper, never()).deleteByIds(anyList());
        verify(nodeMapper, never()).insertBatch(anyList());
    }

    @Test
    void updateDraft_processMissing_throws() {
        when(mapper.selectById(9L)).thenReturn(version());
        when(mapper.updateById(any(DagProcessVersion.class))).thenReturn(1);
        when(processMapper.selectOneByEntity(any())).thenReturn(null);

        ValidationException e = assertThrows(ValidationException.class,
            () -> service.updateDraft(updateReq(9L, "名")));
        assertTrue(e.getMessage().contains("流程不存在"));
    }

    @Test
    void updateDraft_sameName_skipsUpdate() {
        // 名称相同跳过主表更新
        DagProcess same = process();
        same.setDagName("同名");
        when(mapper.selectById(9L)).thenReturn(version());
        when(mapper.updateById(any(DagProcessVersion.class))).thenReturn(1);
        when(processMapper.selectOneByEntity(any())).thenReturn(same);
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of());
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of());

        service.updateDraft(updateReq(9L, "同名"));

        verify(processMapper, never()).updateById(any(DagProcess.class));
    }

    @Test
    void updateDraft_oldNodesOnly_nodeBatchDeleted_edgeDeleteSkipped() {
        // 旧行仅节点存在（边行为空）→ 节点按 id 批量删除，边侧空列表跳过 deleteByIds；插入侧按定义批量插入
        DagNode n1 = nodeRow("start", NodeType.START.getCode(), null);
        n1.setId(11L);
        DagNode n2 = nodeRow("a", null, "h1");
        n2.setId(12L);
        DagNode n3 = nodeRow("end", NodeType.END.getCode(), null);
        n3.setId(13L);
        when(mapper.selectById(9L)).thenReturn(version());
        when(mapper.updateById(any(DagProcessVersion.class))).thenReturn(1);
        when(processMapper.selectOneByEntity(any())).thenReturn(process());
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of(n1, n2, n3));
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of());

        service.updateDraft(updateReq(9L, "新名"));

        ArgumentCaptor<List<Long>> nodeIdsCap = ArgumentCaptor.captor();
        verify(nodeMapper).deleteByIds(nodeIdsCap.capture());
        assertEquals(List.of(11L, 12L, 13L), nodeIdsCap.getValue());
        verify(edgeMapper, never()).deleteByIds(anyList());
        verify(nodeMapper).insertBatch(anyList());
        verify(edgeMapper).insertBatch(anyList());
    }

    @Test
    void updateDraft_emptyDef_skipsBatchSql() {
        // 防御性判空：定义节点/边列表为空时，批量删除与批量插入均跳过，不抛异常
        DagValidator lenientValidator = mock(DagValidator.class);
        when(lenientValidator.validate(any(), any())).thenReturn(List.of());
        ReflectionTestUtils.setField(service, "validator", lenientValidator);
        when(mapper.selectById(9L)).thenReturn(version());
        when(mapper.updateById(any(DagProcessVersion.class))).thenReturn(1);
        when(processMapper.selectOneByEntity(any())).thenReturn(process());
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of());
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of());

        ProcessVersionUpdateReq req = updateReq(9L, "名");
        req.setNodes(List.of());
        req.setEdges(List.of());
        service.updateDraft(req);

        verify(nodeMapper, never()).deleteByIds(anyList());
        verify(edgeMapper, never()).deleteByIds(anyList());
        verify(nodeMapper, never()).insertBatch(anyList());
        verify(edgeMapper, never()).insertBatch(anyList());
    }

    // ---------- publish ----------

    @Test
    void publish_versionMissing_throws() {
        when(mapper.selectById(404L)).thenReturn(null);
        ValidationException e = assertThrows(ValidationException.class, () -> service.publish(404L));
        assertTrue(e.getMessage().contains("版本不存在"));
    }

    @Test
    void publish_validationFailed_throws() {
        // 定义不满足入口/汇点约束 → 发布校验失败
        DagProcessVersion d = version();
        when(mapper.selectById(1L)).thenReturn(d);
        when(mapper.selectOneByEntity(any())).thenReturn(d);
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of(nodeRow("a", null, "h1")));
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of());

        ValidationException e = assertThrows(ValidationException.class, () -> service.publish(1L));
        assertTrue(e.getMessage().contains("发布校验失败"));
    }

    @Test
    void publish_optimisticLockFails_throws() {
        // 并发发布：版本行乐观锁更新 0 行 → 显式拒绝，不得进入节点重建（否则撞 uk_def_node）
        DagProcessVersion d = version();
        when(mapper.selectById(1L)).thenReturn(d);
        when(mapper.selectOneByEntity(any())).thenReturn(d);
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of(
            nodeRow("start", NodeType.START.getCode(), null), nodeRow("a", null, "h1"),
            nodeRow("end", NodeType.END.getCode(), null)));
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of(edgeRow("start", "a"), edgeRow("a", "end")));
        when(mapper.selectByEntity(any())).thenReturn(List.of());
        when(mapper.updateById(any(DagProcessVersion.class))).thenReturn(0);

        ValidationException e = assertThrows(ValidationException.class, () -> service.publish(1L));
        assertTrue(e.getMessage().contains("版本正在被其他操作处理"));
        // 重建被跳过：不发生节点批量插入（旧行删除发生在乐观锁占位之前，不受影响）
        verify(nodeMapper, never()).insertBatch(anyList());
    }

    // ---------- detail / versionList ----------

    @Test
    void detail_success_assemblesResp() {
        DagProcessVersion v = version();
        v.setDagVersion(2);
        v.setStatus(ProcessStatus.PUBLISHED.name());
        when(mapper.selectById(1L)).thenReturn(v);
        when(mapper.selectOneByEntity(any())).thenReturn(v);
        when(nodeMapper.selectByEntity(any())).thenReturn(List.of(
            nodeRow("start", NodeType.START.getCode(), null), nodeRow("n1", null, "h1"),
            nodeRow("end", NodeType.END.getCode(), null)));
        when(edgeMapper.selectByEntity(any())).thenReturn(List.of(edgeRow("start", "n1")));
        when(processMapper.selectOneByEntity(any())).thenReturn(process());

        com.wkclz.micro.dag.bean.resp.ProcessVersionDetailResp resp = service.detail(1L);

        assertEquals(1L, resp.getId());
        assertEquals("d1", resp.getDagCode());
        assertEquals("旧名", resp.getDagName());
        assertEquals(2, resp.getDagVersion());
        assertEquals(ProcessStatus.PUBLISHED.name(), resp.getStatus());
        assertEquals(3, resp.getNodes().size());
        assertEquals(1, resp.getEdges().size());
    }

    @Test
    void detail_notExist_throws() {
        when(mapper.selectById(404L)).thenReturn(null);
        assertThrows(ValidationException.class, () -> service.detail(404L));
    }

    @Test
    void versionList_sortedByVersionDesc() {
        DagProcessVersion v0 = version();
        v0.setDagVersion(0);
        v0.setStatus(ProcessStatus.DRAFT.name());
        DagProcessVersion v1 = version();
        v1.setDagVersion(1);
        v1.setStatus(ProcessStatus.PUBLISHED.name());
        when(mapper.selectByEntity(any())).thenReturn(List.of(v0, v1));

        List<com.wkclz.micro.dag.bean.resp.ProcessVersionResp> list = service.versionList("d1");

        assertEquals(2, list.size());
        assertEquals(1, list.get(0).getDagVersion());
        assertEquals(0, list.get(1).getDagVersion());
        assertEquals(ProcessStatus.DRAFT.name(), list.get(1).getStatus());
    }
}
