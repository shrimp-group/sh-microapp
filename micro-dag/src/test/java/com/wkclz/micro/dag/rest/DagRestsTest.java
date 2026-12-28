package com.wkclz.micro.dag.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.dag.api.NodeContext;
import com.wkclz.micro.dag.api.NodeHandler;
import com.wkclz.micro.dag.api.NodeHandlerRegistry;
import com.wkclz.micro.dag.api.NodeResult;
import com.wkclz.micro.dag.bean.dto.NodeParamDef;
import com.wkclz.micro.dag.bean.entity.DagProcess;
import com.wkclz.micro.dag.bean.req.ExpressionPreviewReq;
import com.wkclz.micro.dag.bean.req.InstancePageReq;
import com.wkclz.micro.dag.bean.req.LaunchReq;
import com.wkclz.micro.dag.bean.req.NodeInterveneReq;
import com.wkclz.micro.dag.bean.req.ProcessCreateReq;
import com.wkclz.micro.dag.bean.req.ProcessVersionCreateReq;
import com.wkclz.micro.dag.bean.req.ProcessVersionUpdateReq;
import com.wkclz.micro.dag.bean.resp.DashboardResp;
import com.wkclz.micro.dag.bean.resp.ExpressionPreviewResp;
import com.wkclz.micro.dag.bean.resp.HandlerInfoResp;
import com.wkclz.micro.dag.bean.resp.InstanceDagViewResp;
import com.wkclz.micro.dag.bean.resp.InstanceResp;
import com.wkclz.micro.dag.bean.resp.NodeDetailResp;
import com.wkclz.micro.dag.bean.resp.ProcessCreateResp;
import com.wkclz.micro.dag.bean.resp.ProcessPageResp;
import com.wkclz.micro.dag.bean.resp.ProcessVersionDetailResp;
import com.wkclz.micro.dag.bean.resp.ProcessVersionResp;
import com.wkclz.micro.dag.core.DagExpressionEvaluator;
import com.wkclz.micro.dag.service.DagInstanceService;
import com.wkclz.micro.dag.service.DagInterventionService;
import com.wkclz.micro.dag.service.DagNodeInstanceService;
import com.wkclz.micro.dag.service.DagProcessService;
import com.wkclz.micro.dag.service.DagProcessVersionService;
import com.wkclz.micro.dag.service.DagStatsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * REST 薄控制器单测：仅验证参数透传与响应包装，业务逻辑在 service 层已覆盖
 */
class DagRestsTest {

    private DagProcessService processService;
    private DagProcessVersionService versionService;
    private DagInstanceService instanceService;
    private DagNodeInstanceService nodeInstanceService;
    private DagInterventionService interventionService;
    private DagStatsService statsService;

    @BeforeEach
    void setUp() {
        processService = mock(DagProcessService.class);
        versionService = mock(DagProcessVersionService.class);
        instanceService = mock(DagInstanceService.class);
        nodeInstanceService = mock(DagNodeInstanceService.class);
        interventionService = mock(DagInterventionService.class);
        statsService = mock(DagStatsService.class);
    }

    // ---------- 流程管理 ----------

    @Test
    void processPage_delegatesToService() {
        DagProcessRest rest = new DagProcessRest();
        ReflectionTestUtils.setField(rest, "service", processService);
        PageData<ProcessPageResp> page = PageData.of(List.of(new ProcessPageResp()), 1L, 1L, 10L);
        when(processService.page(any(DagProcess.class))).thenReturn(page);

        R<PageData<ProcessPageResp>> resp = rest.page(new DagProcess());

        assertEquals(1, resp.getData().getRecords().size());
    }

    @Test
    void processCreate_delegatesToService() {
        DagProcessRest rest = new DagProcessRest();
        ReflectionTestUtils.setField(rest, "service", processService);
        ProcessCreateResp createResp = new ProcessCreateResp();
        when(processService.create(any(ProcessCreateReq.class))).thenReturn(createResp);
        ProcessCreateReq req = new ProcessCreateReq();
        req.setDagName("流程");

        R<ProcessCreateResp> resp = rest.create(req);

        assertEquals(createResp, resp.getData());
    }

    // ---------- 流程版本 ----------

    @Test
    void processVersionRest_allEndpointsDelegate() {
        DagProcessVersionRest rest = new DagProcessVersionRest();
        ReflectionTestUtils.setField(rest, "service", versionService);
        when(versionService.createDraft(any(ProcessVersionCreateReq.class))).thenReturn(100L);
        when(versionService.updateDraft(any(ProcessVersionUpdateReq.class))).thenReturn(101L);
        when(versionService.publish(1L)).thenReturn(3);
        when(versionService.detail(1L)).thenReturn(new ProcessVersionDetailResp());
        when(versionService.versionList("d1")).thenReturn(List.of(new ProcessVersionResp()));

        ProcessVersionCreateReq createReq = new ProcessVersionCreateReq();
        createReq.setDagCode("d1");
        assertEquals(100L, rest.create(createReq).getData());
        ProcessVersionUpdateReq updateReq = new ProcessVersionUpdateReq();
        updateReq.setId(101L);
        assertEquals(101L, rest.update(updateReq).getData());
        assertEquals(3, rest.publish(1L).getData());
        assertNotNull(rest.detail(1L).getData());
        assertEquals(1, rest.versionList("d1").getData().size());
    }

    // ---------- 节点实例与干预 ----------

    @Test
    void nodeInstanceRest_allEndpointsDelegate() {
        DagNodeInstanceRest rest = new DagNodeInstanceRest();
        ReflectionTestUtils.setField(rest, "nodeInstanceService", nodeInstanceService);
        ReflectionTestUtils.setField(rest, "interventionService", interventionService);
        when(nodeInstanceService.nodeDetail("INS-1", "N_a")).thenReturn(new NodeDetailResp());

        assertEquals(NodeDetailResp.class, rest.detail("INS-1", "N_a").getData().getClass());

        NodeInterveneReq req = new NodeInterveneReq();
        req.setInstanceCode("INS-1");
        req.setNodeCode("N_a");
        rest.interrupt("INS-1", "N_a");
        rest.params(req);
        rest.skip(req);
        rest.reset(req);
        rest.rerun(req);
        verify(interventionService).interrupt("INS-1", "N_a");
        verify(interventionService).params(req);
        verify(interventionService).skip(req);
        verify(interventionService).reset(req);
        verify(interventionService).rerun(req);
    }

    // ---------- 流程实例 ----------

    @Test
    void instanceRest_allEndpointsDelegate() {
        DagInstanceRest rest = new DagInstanceRest();
        ReflectionTestUtils.setField(rest, "instanceService", instanceService);
        ReflectionTestUtils.setField(rest, "interventionService", interventionService);
        when(instanceService.launch(any(LaunchReq.class))).thenReturn(9L);
        when(instanceService.page(any(InstancePageReq.class)))
            .thenReturn(PageData.of(List.of(new InstanceResp()), 1L, 1L, 10L));
        when(instanceService.detail("INS-1")).thenReturn(new InstanceDagViewResp());

        assertEquals(9L, rest.launch(new LaunchReq()).getData());
        assertEquals(1, rest.page(new InstancePageReq()).getData().getRecords().size());
        assertNotNull(rest.detail("INS-1").getData());

        rest.terminate("INS-1");
        verify(interventionService).terminate("INS-1");
        rest.rerunFrom(new com.wkclz.micro.dag.bean.req.InstanceRerunFromReq());
        verify(interventionService).rerunFrom(any());
    }

    // ---------- 统计 ----------

    @Test
    void statsRest_delegatesToService() {
        DagStatsRest rest = new DagStatsRest();
        ReflectionTestUtils.setField(rest, "service", statsService);
        DashboardResp dashboard = new DashboardResp();
        when(statsService.dashboard()).thenReturn(dashboard);

        assertEquals(dashboard, rest.dashboard().getData());
    }

    // ---------- 元能力 ----------

    @Test
    void metaRest_handlerList_mapsHandlerInfo() {
        NodeHandlerRegistry registry = new NodeHandlerRegistry();
        NodeHandler systemHandler = new NodeHandler() {
            @Override
            public String nodeCode() { return "h-system"; }
            @Override
            public String category() { return "SYSTEM"; }
            @Override
            public NodeResult execute(NodeContext ctx) { return NodeResult.ok(); }
        };
        NodeHandler demoHandler = new NodeHandler() {
            @Override
            public String nodeCode() { return "h-demo"; }
            @Override
            public String category() { return "DEMO"; }
            @Override
            public NodeResult execute(NodeContext ctx) { return NodeResult.ok(); }
        };
        NodeHandler customHandler = new NodeHandler() {
            @Override
            public String nodeCode() { return "h-custom"; }
            @Override
            public String nodeName() { return "节点X"; }
            // 自定义中文分类：原样下发，供设计器分组展示
            @Override
            public String category() { return "数据示例"; }
            @Override
            public NodeResult execute(NodeContext ctx) { return NodeResult.ok(); }
            @Override
            public List<NodeParamDef> paramSchema() {
                return List.of(NodeParamDef.of("k", "键", com.wkclz.micro.dag.bean.enums.NodeParamType.TEXT));
            }
        };
        // 未覆写 category：默认空串（默认分类）
        NodeHandler defaultHandler = new NodeHandler() {
            @Override
            public String nodeCode() { return "h-default"; }
            @Override
            public NodeResult execute(NodeContext ctx) { return NodeResult.ok(); }
        };
        ReflectionTestUtils.setField(registry, "handlerList",
            List.of(systemHandler, demoHandler, customHandler, defaultHandler));
        registry.init();

        DagMetaRest rest = new DagMetaRest();
        ReflectionTestUtils.setField(rest, "registry", registry);
        ReflectionTestUtils.setField(rest, "evaluator", new DagExpressionEvaluator());

        R<List<HandlerInfoResp>> resp = rest.handlerList();

        assertEquals(4, resp.getData().size());
        // 保留值 SYSTEM/DEMO 原样下发
        assertEquals("SYSTEM", byCode(resp.getData(), "h-system").getCategory());
        assertEquals("DEMO", byCode(resp.getData(), "h-demo").getCategory());
        // 自定义中文分类原样下发
        assertEquals("数据示例", byCode(resp.getData(), "h-custom").getCategory());
        // 未覆写时默认空串下发
        assertEquals("", byCode(resp.getData(), "h-default").getCategory());
        // 其余字段映射：nodeName 默认取 nodeCode、paramSchema 透传
        assertEquals("节点X", byCode(resp.getData(), "h-custom").getName());
        assertEquals(1, byCode(resp.getData(), "h-custom").getParamSchema().size());
        assertEquals("h-default", byCode(resp.getData(), "h-default").getName());
    }

    /** registry 底层为 HashMap，all() 顺序不保证，按 code 定位 */
    private static HandlerInfoResp byCode(List<HandlerInfoResp> list, String code) {
        return list.stream().filter(i -> i.getCode().equals(code)).findFirst().orElseThrow();
    }

    @Test
    void metaRest_expressionPreview_okAndError() {
        DagMetaRest rest = new DagMetaRest();
        ReflectionTestUtils.setField(rest, "registry", new NodeHandlerRegistry());
        ReflectionTestUtils.setField(rest, "evaluator", new DagExpressionEvaluator());

        ExpressionPreviewReq ok = new ExpressionPreviewReq();
        ok.setExpression("${ctx.t} == 'x'");
        ok.setCtx(Map.of("t", "x"));
        ExpressionPreviewResp okResp = rest.expressionPreview(ok).getData();
        assertTrue(okResp.getParseOk());
        assertEquals(true, okResp.getResult());

        ExpressionPreviewReq bad = new ExpressionPreviewReq();
        bad.setExpression("${ctx.t} >>>>");
        ExpressionPreviewResp badResp = rest.expressionPreview(bad).getData();
        assertFalse(badResp.getParseOk());
        assertNotNull(badResp.getErrorMsg());
    }
}
