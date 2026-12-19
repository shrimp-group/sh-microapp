package com.wkclz.micro.flowable.service;

import com.wkclz.core.base.R;
import com.wkclz.flowable.client.bean.req.InstanceIdReq;
import com.wkclz.flowable.client.bean.resp.HistoryActivityResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.flowable.client.flowable.HistoryClient;
import com.wkclz.micro.flowable.bean.entity.FlowableApply;
import com.wkclz.micro.flowable.bean.entity.FlowableCcRecord;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.enums.NodeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 抄送服务单元测试（纯 Mockito）
 * 覆盖：空参短路、申请单缺失/无 CC 节点/无未完成活动跳过、目标解析（空目标跳过/批内去重/解析异常降级）、
 * 幂等过滤、唯一索引冲突逐条兜底、整体异常降级不抛
 */
@ExtendWith(MockitoExtension.class)
class FlowableCcServiceTest {

    @Mock
    private HistoryClient historyClient;
    @Mock
    private FlowableApplyService applyService;
    @Mock
    private FlowableNodeConfigService nodeConfigService;
    @Mock
    private FlowableCcRecordService ccRecordService;

    private FlowableCcService service;

    @BeforeEach
    void setUp() {
        service = new FlowableCcService();
        ReflectionTestUtils.setField(service, "flowableClient", new FlowableClient(null, null, null, null, historyClient));
        ReflectionTestUtils.setField(service, "applyService", applyService);
        ReflectionTestUtils.setField(service, "nodeConfigService", nodeConfigService);
        ReflectionTestUtils.setField(service, "ccRecordService", ccRecordService);
    }

    private FlowableApply apply() {
        FlowableApply apply = new FlowableApply();
        apply.setId(1L);
        apply.setProcInsId("PI1");
        apply.setProcDefId("flow_1");
        apply.setDesignCode("flow_1");
        apply.setStartUserId("U001");
        return apply;
    }

    private FlowableNodeConfig ccNode(String nodeKey) {
        FlowableNodeConfig node = new FlowableNodeConfig();
        node.setNodeKey(nodeKey);
        node.setNodeName("抄送-" + nodeKey);
        node.setNodeType(NodeType.CC.name());
        node.setProcessVersion(3);
        node.setAssigneeType("USER");
        node.setAssigneeValue("U002");
        return node;
    }

    private HistoryActivityResp activeActivity(String activityId) {
        HistoryActivityResp activity = new HistoryActivityResp();
        activity.setActivityId(activityId);
        activity.setActivityName("抄送");
        return activity;
    }

    private void stubCcNodes(FlowableNodeConfig... nodes) {
        when(nodeConfigService.selectLatestPublishedByProcessCodes(eq(List.of("flow_1")))).thenReturn(List.of(nodes));
    }

    private void stubActiveActivities(String... activityIds) {
        List<HistoryActivityResp> activities = Arrays.stream(activityIds).map(this::activeActivity).toList();
        doReturn(R.ok(activities)).when(historyClient).activityList(any(InstanceIdReq.class));
    }

    @Test
    void detectAndRecordShouldShortCircuitOnBlankProcInsId() {
        service.detectAndRecord(null);
        service.detectAndRecord("");
        verify(applyService, never()).selectByProcInsId(any());
    }

    @Test
    void detectAndRecordShouldSkipWhenApplyMissing() {
        when(applyService.selectByProcInsId("PI1")).thenReturn(null);

        service.detectAndRecord("PI1");

        verify(historyClient, never()).activityList(any(InstanceIdReq.class));
    }

    @Test
    void detectAndRecordShouldSkipWhenNoCcNodes() {
        when(applyService.selectByProcInsId("PI1")).thenReturn(apply());
        FlowableNodeConfig approval = new FlowableNodeConfig();
        approval.setNodeKey("task_1");
        approval.setNodeType(NodeType.APPROVAL.name());
        when(nodeConfigService.selectLatestPublishedByProcessCodes(eq(List.of("flow_1")))).thenReturn(List.of(approval));

        service.detectAndRecord("PI1");

        verify(historyClient, never()).activityList(any(InstanceIdReq.class));
    }

    @Test
    void detectAndRecordShouldSkipWhenActivityListMissing() {
        when(applyService.selectByProcInsId("PI1")).thenReturn(apply());
        stubCcNodes(ccNode("cc_1"));
        doReturn(R.ok(null)).when(historyClient).activityList(any(InstanceIdReq.class));

        service.detectAndRecord("PI1");

        verify(ccRecordService, never()).selectByProcInsIdAndNodeKeys(any(), any());
    }

    @Test
    void detectAndRecordShouldSkipWhenNoActiveActivity() {
        when(applyService.selectByProcInsId("PI1")).thenReturn(apply());
        stubCcNodes(ccNode("cc_1"));
        HistoryActivityResp finished = activeActivity("cc_1");
        finished.setEndTime(java.time.LocalDateTime.now());
        doReturn(R.ok(List.of(finished))).when(historyClient).activityList(any(InstanceIdReq.class));

        service.detectAndRecord("PI1");

        verify(ccRecordService, never()).selectByProcInsIdAndNodeKeys(any(), any());
    }

    @Test
    void detectAndRecordShouldGenerateRecordsWithResolvedTargets() {
        when(applyService.selectByProcInsId("PI1")).thenReturn(apply());
        FlowableNodeConfig node = ccNode("cc_1");
        stubCcNodes(node);
        stubActiveActivities("cc_1");
        when(ccRecordService.selectByProcInsIdAndNodeKeys(eq("PI1"), anyList())).thenReturn(List.of());
        when(nodeConfigService.resolveAssignees(same(node), eq("flow_1"), eq("U001")))
                .thenReturn(Arrays.asList("U002", "", null, "U003"));

        service.detectAndRecord("PI1");

        // 空串与 null 目标过滤，批内有效目标生成记录
        ArgumentCaptor<List<FlowableCcRecord>> captor = ArgumentCaptor.forClass(List.class);
        verify(ccRecordService).insertBatch(captor.capture());
        List<FlowableCcRecord> records = captor.getValue();
        assertEquals(2, records.size());
        FlowableCcRecord first = records.get(0);
        assertEquals("U002", first.getCcUser());
        assertEquals("PI1", first.getProcInsId());
        assertEquals("flow_1", first.getProcDefId());
        assertEquals(Long.valueOf(1L), first.getApplyId());
        assertEquals("flow_1", first.getProcessCode());
        assertEquals(Integer.valueOf(3), first.getProcessVersion());
        assertEquals("cc_1", first.getNodeKey());
        assertEquals("抄送-cc_1", first.getNodeName());
        assertEquals(Integer.valueOf(0), first.getReadFlag());
        assertEquals("U003", records.get(1).getCcUser());
    }

    @Test
    void detectAndRecordShouldFilterExistingRecords() {
        when(applyService.selectByProcInsId("PI1")).thenReturn(apply());
        FlowableNodeConfig node = ccNode("cc_1");
        stubCcNodes(node);
        stubActiveActivities("cc_1");
        FlowableCcRecord existing = new FlowableCcRecord();
        existing.setNodeKey("cc_1");
        existing.setCcUser("U002");
        when(ccRecordService.selectByProcInsIdAndNodeKeys(eq("PI1"), anyList())).thenReturn(List.of(existing));
        when(nodeConfigService.resolveAssignees(same(node), eq("flow_1"), eq("U001"))).thenReturn(List.of("U002", "U003"));

        service.detectAndRecord("PI1");

        // 已存在 (nodeKey, ccUser) 幂等过滤，仅生成新目标记录
        ArgumentCaptor<List<FlowableCcRecord>> captor = ArgumentCaptor.forClass(List.class);
        verify(ccRecordService).insertBatch(captor.capture());
        assertEquals(1, captor.getValue().size());
        assertEquals("U003", captor.getValue().get(0).getCcUser());
    }

    @Test
    void detectAndRecordShouldDeduplicateWithinBatch() {
        when(applyService.selectByProcInsId("PI1")).thenReturn(apply());
        FlowableNodeConfig node = ccNode("cc_1");
        stubCcNodes(node);
        stubActiveActivities("cc_1");
        when(ccRecordService.selectByProcInsIdAndNodeKeys(any(), any())).thenReturn(List.of());
        when(nodeConfigService.resolveAssignees(same(node), eq("flow_1"), eq("U001"))).thenReturn(List.of("U002", "U002"));

        service.detectAndRecord("PI1");

        ArgumentCaptor<List<FlowableCcRecord>> captor = ArgumentCaptor.forClass(List.class);
        verify(ccRecordService).insertBatch(captor.capture());
        assertEquals(1, captor.getValue().size());
    }

    @Test
    void detectAndRecordShouldSkipWhenTargetEmpty() {
        when(applyService.selectByProcInsId("PI1")).thenReturn(apply());
        FlowableNodeConfig node = ccNode("cc_1");
        stubCcNodes(node);
        stubActiveActivities("cc_1");
        when(ccRecordService.selectByProcInsIdAndNodeKeys(any(), any())).thenReturn(List.of());
        // 解析为空直接跳过，不套用空审批人策略
        when(nodeConfigService.resolveAssignees(same(node), eq("flow_1"), eq("U001"))).thenReturn(List.of());

        service.detectAndRecord("PI1");

        verify(ccRecordService, never()).insertBatch(anyList());
    }

    @Test
    void detectAndRecordShouldDegradeWhenResolveFailed() {
        when(applyService.selectByProcInsId("PI1")).thenReturn(apply());
        FlowableNodeConfig broken = ccNode("cc_1");
        FlowableNodeConfig healthy = ccNode("cc_2");
        stubCcNodes(broken, healthy);
        stubActiveActivities("cc_1", "cc_2");
        when(ccRecordService.selectByProcInsIdAndNodeKeys(eq("PI1"), anyList())).thenReturn(List.of());
        when(nodeConfigService.resolveAssignees(argThat(n -> n != null && "cc_1".equals(n.getNodeKey())), any(), any()))
                .thenThrow(new IllegalStateException("spi down"));
        when(nodeConfigService.resolveAssignees(argThat(n -> n != null && "cc_2".equals(n.getNodeKey())), any(), any()))
                .thenReturn(List.of("U002"));

        service.detectAndRecord("PI1");

        // 解析异常仅降级跳过该节点，其余节点正常生成
        ArgumentCaptor<List<FlowableCcRecord>> captor = ArgumentCaptor.forClass(List.class);
        verify(ccRecordService).insertBatch(captor.capture());
        assertEquals(1, captor.getValue().size());
        assertEquals("cc_2", captor.getValue().get(0).getNodeKey());
    }

    @Test
    void detectAndRecordShouldFallBackPerRecordOnDuplicateKey() {
        when(applyService.selectByProcInsId("PI1")).thenReturn(apply());
        FlowableNodeConfig node = ccNode("cc_1");
        stubCcNodes(node);
        stubActiveActivities("cc_1");
        when(ccRecordService.selectByProcInsIdAndNodeKeys(any(), any())).thenReturn(List.of());
        when(nodeConfigService.resolveAssignees(same(node), eq("flow_1"), eq("U001"))).thenReturn(List.of("U002", "U003"));
        doThrow(new DuplicateKeyException("dup")).when(ccRecordService).insertBatch(anyList());
        // 逐条兜底：首条仍冲突跳过，次条写入成功
        when(ccRecordService.insert(any(FlowableCcRecord.class)))
                .thenThrow(new DuplicateKeyException("dup"))
                .thenReturn(1);

        assertDoesNotThrow(() -> service.detectAndRecord("PI1"));

        verify(ccRecordService).insertBatch(anyList());
        verify(ccRecordService, org.mockito.Mockito.times(2)).insert(any(FlowableCcRecord.class));
    }

    @Test
    void detectAndRecordShouldSwallowUnexpectedFailure() {
        when(applyService.selectByProcInsId("PI1")).thenThrow(new IllegalStateException("db down"));

        assertDoesNotThrow(() -> service.detectAndRecord("PI1"));

        verify(ccRecordService, never()).insertBatch(anyList());
    }
}
