package com.wkclz.micro.flowable.service;

import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.flowable.client.bean.req.ProcInsIdsReq;
import com.wkclz.flowable.client.bean.resp.ActiveTaskResp;
import com.wkclz.flowable.client.bean.resp.InstanceActiveTaskResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.flowable.client.flowable.TaskClient;
import com.wkclz.micro.flowable.bean.dto.FlowableNotifyContext;
import com.wkclz.micro.flowable.bean.entity.FlowableNotifyRecord;
import com.wkclz.micro.flowable.bean.req.TaskUrgeReq;
import com.wkclz.micro.flowable.bean.resp.ApplyPageResp;
import com.wkclz.micro.flowable.config.FlowableNotifyProperties;
import com.wkclz.micro.flowable.mapper.FlowableNotifyRecordMapper;
import com.wkclz.micro.flowable.spi.FlowableNotifySpi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 待办提醒检测服务单元测试（纯 Mockito）
 * 覆盖：空参短路、总开关关闭/申请单缺失/活动任务空/审批人空跳过、无任务明细实例分组过滤、
 * 按节点分组发送（同人跨节点分组、同人同节点去重）、幂等过滤（部分命中/全部命中/nodeKey 为 NULL 记录）、
 * SPI 异常降级、意外异常整体降级、落库唯一索引冲突跳过、nodeKey/taskName 空兜底空串；
 * 催办：开关关闭/申请单缺失/非运行中/非发起人/无活动任务拒绝、全部频控（剩余分钟提示）、
 * 部分频控（跨节点同人分组消失）、SPI 异常降级、正常落记录、冲突转更新、无历史记录冲突跳过
 */
@ExtendWith(MockitoExtension.class)
class FlowableNotifyServiceTest {

    @Mock
    private TaskClient taskClient;
    @Mock
    private FlowableApplyService applyService;
    @Mock
    private FlowableNotifyRecordMapper notifyRecordMapper;
    @Mock
    private FlowableNotifySpi notifySpi;

    private FlowableNotifyService service;
    private FlowableNotifyProperties properties;
    private MockedStatic<IdentityContext> identity;

    @BeforeEach
    void setUp() {
        service = new FlowableNotifyService();
        ReflectionTestUtils.setField(service, "flowableClient", new FlowableClient(null, null, null, taskClient, null));
        ReflectionTestUtils.setField(service, "applyService", applyService);
        ReflectionTestUtils.setField(service, "notifyRecordMapper", notifyRecordMapper);
        properties = new FlowableNotifyProperties();
        ReflectionTestUtils.setField(service, "notifyProperties", properties);
        ReflectionTestUtils.setField(service, "notifySpi", notifySpi);
    }

    @AfterEach
    void closeIdentity() {
        if (identity != null) {
            identity.close();
        }
    }

    private void openIdentity() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("U001");
    }

    private ApplyPageResp apply() {
        ApplyPageResp apply = new ApplyPageResp();
        apply.setId(1L);
        apply.setApplyCode("apply_1");
        apply.setProcInsId("PI1");
        apply.setDesignCode("flow_1");
        apply.setDesignName("请假流程");
        apply.setBusinessType("LEAVE");
        apply.setBusinessSummary("请假 3 天");
        apply.setStartUserId("U001");
        return apply;
    }

    private ActiveTaskResp task(String nodeKey, String taskName, String assignee) {
        ActiveTaskResp task = new ActiveTaskResp();
        task.setTaskDefinitionKey(nodeKey);
        task.setTaskName(taskName);
        task.setAssignee(assignee);
        return task;
    }

    private void stubActiveTaskAssemblies(InstanceActiveTaskResp... assemblies) {
        doReturn(R.ok(List.of(assemblies))).when(taskClient).activeTaskList(any(ProcInsIdsReq.class));
    }

    private InstanceActiveTaskResp assembly(ActiveTaskResp... tasks) {
        InstanceActiveTaskResp assembly = new InstanceActiveTaskResp();
        assembly.setProcessInstanceId("PI1");
        assembly.setTasks(List.of(tasks));
        return assembly;
    }

    private void stubActiveTasks(ActiveTaskResp... tasks) {
        stubActiveTaskAssemblies(assembly(tasks));
    }

    private void stubExistingRecords(FlowableNotifyRecord... records) {
        when(notifyRecordMapper.selectByProcInsIdAndTypeAndUsers(eq("PI1"), eq("TODO"), anyList()))
                .thenReturn(List.of(records));
    }

    private FlowableNotifyRecord existingRecord(String nodeKey, String userCode) {
        FlowableNotifyRecord record = new FlowableNotifyRecord();
        record.setNodeKey(nodeKey);
        record.setUserCode(userCode);
        return record;
    }

    @Test
    void detectAndNotifyShouldShortCircuitOnBlankProcInsId() {
        service.detectAndNotify(null);
        service.detectAndNotify("");

        verifyNoInteractions(applyService, taskClient, notifySpi);
    }

    @Test
    void detectAndNotifyShouldSkipWhenDisabled() {
        properties.setEnabled(0);

        service.detectAndNotify("PI1");

        verifyNoInteractions(applyService, taskClient, notifySpi);
    }

    @Test
    void detectAndNotifyShouldSkipWhenApplyMissing() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(null);

        service.detectAndNotify("PI1");

        verify(taskClient, never()).activeTaskList(any(ProcInsIdsReq.class));
    }

    @Test
    void detectAndNotifyShouldSkipWhenActiveTaskDataMissing() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply());
        doReturn(R.ok(null)).when(taskClient).activeTaskList(any(ProcInsIdsReq.class));

        service.detectAndNotify("PI1");

        verifyNoInteractions(notifySpi);
        verify(notifyRecordMapper, never()).selectByProcInsIdAndTypeAndUsers(any(), any(), any());
    }

    @Test
    void detectAndNotifyShouldSkipAssemblyWithoutTasks() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply());
        // 无任务明细的实例分组被过滤，仅有效分组发送
        InstanceActiveTaskResp withoutTasks = new InstanceActiveTaskResp();
        withoutTasks.setProcessInstanceId("PI0");
        stubActiveTaskAssemblies(withoutTasks, assembly(task("task_1", "部门审批", "U002")));
        stubExistingRecords();

        service.detectAndNotify("PI1");

        verify(notifySpi, times(1)).onTodoCreated(any(FlowableNotifyContext.class));
    }

    @Test
    void detectAndNotifyShouldSkipWhenAssigneeEmpty() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply());
        stubActiveTasks(task("task_1", "部门审批", null), task("task_2", "主管审批", ""));

        service.detectAndNotify("PI1");

        verifyNoInteractions(notifySpi);
        verify(notifyRecordMapper, never()).selectByProcInsIdAndTypeAndUsers(any(), any(), any());
    }

    @Test
    void detectAndNotifyShouldSendGroupedByNodeAndRecordTodo() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply());
        // 同人跨节点分组发送（task_1/task_2 各一组），同人同节点去重
        stubActiveTasks(task("task_1", "部门审批", "U002"), task("task_1", "部门审批", "U002"),
                task("task_1", "部门审批", "U003"), task("task_2", "主管审批", "U002"));
        stubExistingRecords();

        service.detectAndNotify("PI1");

        ArgumentCaptor<FlowableNotifyContext> contextCaptor = ArgumentCaptor.forClass(FlowableNotifyContext.class);
        verify(notifySpi, times(2)).onTodoCreated(contextCaptor.capture());
        List<FlowableNotifyContext> contexts = contextCaptor.getAllValues();
        FlowableNotifyContext first = contexts.get(0);
        assertEquals(Long.valueOf(1L), first.getApplyId());
        assertEquals("apply_1", first.getApplyCode());
        assertEquals("PI1", first.getProcInsId());
        assertEquals("flow_1", first.getProcessCode());
        assertEquals("请假流程", first.getProcessName());
        assertEquals("LEAVE", first.getBusinessType());
        assertEquals("请假 3 天", first.getBusinessSummary());
        assertEquals("U001", first.getStartUserId());
        assertEquals("task_1", first.getNodeKey());
        assertEquals("部门审批", first.getNodeName());
        assertEquals(List.of("U002", "U003"), first.getToUserCodes());
        assertEquals("task_2", contexts.get(1).getNodeKey());
        assertEquals(List.of("U002"), contexts.get(1).getToUserCodes());

        ArgumentCaptor<FlowableNotifyRecord> recordCaptor = ArgumentCaptor.forClass(FlowableNotifyRecord.class);
        verify(notifyRecordMapper, times(3)).insert(recordCaptor.capture());
        List<FlowableNotifyRecord> records = recordCaptor.getAllValues();
        assertEquals(3, records.size());
        FlowableNotifyRecord firstRecord = records.get(0);
        assertEquals("TODO", firstRecord.getNotifyType());
        assertEquals("PI1", firstRecord.getProcInsId());
        assertEquals("task_1", firstRecord.getNodeKey());
        assertEquals("U002", firstRecord.getUserCode());
        assertNotNull(firstRecord.getNotifyTime());
        assertEquals("U003", records.get(1).getUserCode());
        assertEquals("U002", records.get(2).getUserCode());
        assertEquals("task_2", records.get(2).getNodeKey());
    }

    @Test
    void detectAndNotifyShouldFilterExistingRecords() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply());
        stubActiveTasks(task("task_1", "部门审批", "U002"), task("task_1", "部门审批", "U003"));
        // (task_1|U002) 已提醒，幂等命中仅发送新目标
        stubExistingRecords(existingRecord("task_1", "U002"));

        service.detectAndNotify("PI1");

        ArgumentCaptor<FlowableNotifyContext> captor = ArgumentCaptor.forClass(FlowableNotifyContext.class);
        verify(notifySpi, times(1)).onTodoCreated(captor.capture());
        assertEquals(List.of("U003"), captor.getValue().getToUserCodes());
        verify(notifyRecordMapper, times(1)).insert(any(FlowableNotifyRecord.class));
    }

    @Test
    void detectAndNotifyShouldSkipWhenAllFiltered() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply());
        stubActiveTasks(task("task_1", "部门审批", "U002"));
        stubExistingRecords(existingRecord("task_1", "U002"));

        service.detectAndNotify("PI1");

        verify(notifySpi, never()).onTodoCreated(any(FlowableNotifyContext.class));
        verify(notifyRecordMapper, never()).insert(any(FlowableNotifyRecord.class));
    }

    @Test
    void detectAndNotifyShouldFilterRecordWithNullNodeKey() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply());
        stubActiveTasks(task(null, "部门审批", "U002"));
        // 历史记录 nodeKey 为 NULL（如历史数据），统一空串口径后幂等命中不再重复提醒
        stubExistingRecords(existingRecord(null, "U002"));

        service.detectAndNotify("PI1");

        verify(notifySpi, never()).onTodoCreated(any(FlowableNotifyContext.class));
        verify(notifyRecordMapper, never()).insert(any(FlowableNotifyRecord.class));
    }

    @Test
    void detectAndNotifyShouldDegradeWhenSpiFailed() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply());
        stubActiveTasks(task("task_1", "部门审批", "U002"), task("task_2", "主管审批", "U003"));
        stubExistingRecords();
        doThrow(new IllegalStateException("msg center down")).when(notifySpi)
                .onTodoCreated(org.mockito.ArgumentMatchers.argThat(c -> c != null && "task_1".equals(c.getNodeKey())));

        assertDoesNotThrow(() -> service.detectAndNotify("PI1"));

        // 首组发送失败降级不落库，其余组正常发送与落库
        verify(notifyRecordMapper, never()).insert(org.mockito.ArgumentMatchers.argThat(r ->
                r != null && "task_1".equals(r.getNodeKey())));
        verify(notifyRecordMapper, times(1)).insert(org.mockito.ArgumentMatchers.argThat(r ->
                r != null && "task_2".equals(r.getNodeKey())));
    }

    @Test
    void detectAndNotifyShouldDegradeWhenUnexpectedError() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenThrow(new IllegalStateException("unexpected"));

        assertDoesNotThrow(() -> service.detectAndNotify("PI1"));

        // 意外异常整体降级不抛出，不影响发起/审批主流程
        verifyNoInteractions(taskClient, notifySpi, notifyRecordMapper);
    }

    @Test
    void detectAndNotifyShouldSkipDuplicateKeyOnInsert() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply());
        stubActiveTasks(task("task_1", "部门审批", "U002"), task("task_1", "部门审批", "U003"));
        stubExistingRecords();
        doThrow(new DuplicateKeyException("dup")).when(notifyRecordMapper)
                .insert(org.mockito.ArgumentMatchers.argThat(r -> r != null && "U002".equals(r.getUserCode())));

        assertDoesNotThrow(() -> service.detectAndNotify("PI1"));

        // 冲突记录跳过不影响其他目标落库
        verify(notifyRecordMapper, times(2)).insert(any(FlowableNotifyRecord.class));
    }

    @Test
    void detectAndNotifyShouldWriteEmptyNodeKeyWhenNull() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply());
        stubActiveTasks(task(null, "部门审批", "U002"));
        stubExistingRecords();

        service.detectAndNotify("PI1");

        // nodeKey 为空统一写空串（MySQL 唯一索引对 NULL 不去重，保证幂等）
        ArgumentCaptor<FlowableNotifyContext> contextCaptor = ArgumentCaptor.forClass(FlowableNotifyContext.class);
        verify(notifySpi).onTodoCreated(contextCaptor.capture());
        assertEquals("", contextCaptor.getValue().getNodeKey());
        ArgumentCaptor<FlowableNotifyRecord> recordCaptor = ArgumentCaptor.forClass(FlowableNotifyRecord.class);
        verify(notifyRecordMapper).insert(recordCaptor.capture());
        assertEquals("", recordCaptor.getValue().getNodeKey());
    }

    @Test
    void detectAndNotifyShouldWriteEmptyNodeNameWhenNull() {
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply());
        stubActiveTasks(task("task_1", null, "U002"));
        stubExistingRecords();

        service.detectAndNotify("PI1");

        // taskName 为空统一空串 nodeName
        ArgumentCaptor<FlowableNotifyContext> captor = ArgumentCaptor.forClass(FlowableNotifyContext.class);
        verify(notifySpi).onTodoCreated(captor.capture());
        assertEquals("", captor.getValue().getNodeName());
        assertEquals("task_1", captor.getValue().getNodeKey());
        assertEquals(List.of("U002"), captor.getValue().getToUserCodes());
    }

    // ==================== 催办 ====================

    private TaskUrgeReq urgeReq() {
        TaskUrgeReq req = new TaskUrgeReq();
        req.setProcInsId("PI1");
        return req;
    }

    private FlowableNotifyRecord urgeRecord(Long id, String userCode, LocalDateTime notifyTime) {
        FlowableNotifyRecord record = new FlowableNotifyRecord();
        record.setId(id);
        record.setUserCode(userCode);
        record.setNotifyTime(notifyTime);
        return record;
    }

    @Test
    void urgeShouldRejectWhenNotifyDisabled() {
        properties.setEnabled(0);
        openIdentity();

        assertThrows(ValidationException.class, () -> service.urge(urgeReq()));

        verifyNoInteractions(applyService, taskClient, notifySpi, notifyRecordMapper);
    }

    @Test
    void urgeShouldRejectWhenApplyMissing() {
        openIdentity();
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(null);

        ValidationException e = assertThrows(ValidationException.class, () -> service.urge(urgeReq()));

        assertEquals("流程申请单不存在", e.getMessage());
        verify(taskClient, never()).activeTaskList(any(ProcInsIdsReq.class));
    }

    @Test
    void urgeShouldRejectWhenStatusNotRunning() {
        openIdentity();
        ApplyPageResp apply = apply();
        apply.setStatus("APPROVED");
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply);

        ValidationException e = assertThrows(ValidationException.class, () -> service.urge(urgeReq()));

        assertEquals("流程已结束，无需催办", e.getMessage());
        verify(taskClient, never()).activeTaskList(any(ProcInsIdsReq.class));
    }

    @Test
    void urgeShouldRejectWhenNotStarter() {
        openIdentity();
        ApplyPageResp apply = apply();
        apply.setStatus("RUNNING");
        apply.setStartUserId("U002");
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply);

        ValidationException e = assertThrows(ValidationException.class, () -> service.urge(urgeReq()));

        assertEquals("仅流程发起人可催办", e.getMessage());
        verify(taskClient, never()).activeTaskList(any(ProcInsIdsReq.class));
    }

    @Test
    void urgeShouldRejectWhenNoActiveTask() {
        openIdentity();
        ApplyPageResp apply = apply();
        apply.setStatus("RUNNING");
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply);
        doReturn(R.ok(null)).when(taskClient).activeTaskList(any(ProcInsIdsReq.class));

        ValidationException e = assertThrows(ValidationException.class, () -> service.urge(urgeReq()));

        assertEquals("流程已结束，无需催办", e.getMessage());
        verifyNoInteractions(notifySpi, notifyRecordMapper);
    }

    @Test
    void urgeShouldRejectWhenAllRateLimited() {
        openIdentity();
        ApplyPageResp apply = apply();
        apply.setStatus("RUNNING");
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply);
        stubActiveTasks(task("task_1", "部门审批", "U002"));
        // 10 分钟前催办过，间隔 30 分钟还剩 20 分钟
        when(notifyRecordMapper.selectLatestUrge("PI1", "U002"))
                .thenReturn(urgeRecord(10L, "U002", LocalDateTime.now().minusMinutes(10)));

        ValidationException e = assertThrows(ValidationException.class, () -> service.urge(urgeReq()));

        assertTrue(e.getMessage().contains("催办过于频繁"));
        assertTrue(e.getMessage().contains("20"));
        verifyNoInteractions(notifySpi);
        verify(notifyRecordMapper, never()).insert(any(FlowableNotifyRecord.class));
        verify(notifyRecordMapper, never()).updateNotifyTime(any(), any());
    }

    @Test
    void urgeShouldUrgeUnlimitedUsersWhenPartiallyLimited() {
        openIdentity();
        ApplyPageResp apply = apply();
        apply.setStatus("RUNNING");
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply);
        // U002 跨节点被频控，task_1 仅剩 U003、task_2 整组消失
        stubActiveTasks(task("task_1", "部门审批", "U002"), task("task_1", "部门审批", "U003"),
                task("task_2", "主管审批", "U002"));
        when(notifyRecordMapper.selectLatestUrge("PI1", "U002"))
                .thenReturn(urgeRecord(10L, "U002", LocalDateTime.now().minusMinutes(10)));
        when(notifyRecordMapper.selectLatestUrge("PI1", "U003")).thenReturn(null);

        int urged = service.urge(urgeReq());

        assertEquals(1, urged);
        ArgumentCaptor<FlowableNotifyContext> captor = ArgumentCaptor.forClass(FlowableNotifyContext.class);
        verify(notifySpi, times(1)).onUrge(captor.capture());
        assertEquals(List.of("U003"), captor.getValue().getToUserCodes());
        verify(notifyRecordMapper, times(1)).insert(org.mockito.ArgumentMatchers.argThat(r ->
                r != null && "U003".equals(r.getUserCode())));
    }

    @Test
    void urgeShouldDegradeWhenSpiFailed() {
        openIdentity();
        ApplyPageResp apply = apply();
        apply.setStatus("RUNNING");
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply);
        stubActiveTasks(task("task_1", "部门审批", "U002"), task("task_2", "主管审批", "U003"));
        doThrow(new IllegalStateException("msg center down")).when(notifySpi)
                .onUrge(org.mockito.ArgumentMatchers.argThat(c -> c != null && "task_1".equals(c.getNodeKey())));

        int urged = assertDoesNotThrow(() -> service.urge(urgeReq()));

        // 首组发送失败降级不落库，其余组正常发送与落库
        assertEquals(1, urged);
        verify(notifyRecordMapper, never()).insert(org.mockito.ArgumentMatchers.argThat(r ->
                r != null && "task_1".equals(r.getNodeKey())));
        verify(notifyRecordMapper, times(1)).insert(org.mockito.ArgumentMatchers.argThat(r ->
                r != null && "task_2".equals(r.getNodeKey())));
    }

    @Test
    void urgeShouldInsertRecordOnNormalUrge() {
        openIdentity();
        ApplyPageResp apply = apply();
        apply.setStatus("RUNNING");
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply);
        stubActiveTasks(task("task_1", "部门审批", "U002"));

        int urged = service.urge(urgeReq());

        assertEquals(1, urged);
        ArgumentCaptor<FlowableNotifyContext> contextCaptor = ArgumentCaptor.forClass(FlowableNotifyContext.class);
        verify(notifySpi).onUrge(contextCaptor.capture());
        FlowableNotifyContext context = contextCaptor.getValue();
        assertEquals(Long.valueOf(1L), context.getApplyId());
        assertEquals("PI1", context.getProcInsId());
        assertEquals("请假流程", context.getProcessName());
        assertEquals("部门审批", context.getNodeName());
        assertEquals("task_1", context.getNodeKey());
        assertEquals(List.of("U002"), context.getToUserCodes());
        ArgumentCaptor<FlowableNotifyRecord> recordCaptor = ArgumentCaptor.forClass(FlowableNotifyRecord.class);
        verify(notifyRecordMapper).insert(recordCaptor.capture());
        FlowableNotifyRecord record = recordCaptor.getValue();
        assertEquals("URGE", record.getNotifyType());
        assertEquals("PI1", record.getProcInsId());
        assertEquals("task_1", record.getNodeKey());
        assertEquals("U002", record.getUserCode());
        assertNotNull(record.getNotifyTime());
    }

    @Test
    void urgeShouldUpdateNotifyTimeOnDuplicateKey() {
        openIdentity();
        ApplyPageResp apply = apply();
        apply.setStatus("RUNNING");
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply);
        stubActiveTasks(task("task_1", "部门审批", "U002"));
        // 60 分钟前催办过（超 30 分钟间隔不受频控），落库撞唯一索引转刷新记录
        when(notifyRecordMapper.selectLatestUrge("PI1", "U002"))
                .thenReturn(urgeRecord(99L, "U002", LocalDateTime.now().minusMinutes(60)));
        doThrow(new DuplicateKeyException("dup")).when(notifyRecordMapper).insert(any(FlowableNotifyRecord.class));

        int urged = assertDoesNotThrow(() -> service.urge(urgeReq()));

        assertEquals(1, urged);
        verify(notifyRecordMapper).updateNotifyTime(eq(99L), any(LocalDateTime.class));
    }

    @Test
    void urgeShouldSkipUpdateWhenDuplicateKeyWithoutLatestRecord() {
        openIdentity();
        ApplyPageResp apply = apply();
        apply.setStatus("RUNNING");
        when(applyService.selectByProcInsIdWithProcess("PI1")).thenReturn(apply);
        stubActiveTasks(task("task_1", "部门审批", "U002"));
        // 无可复用记录（如历史记录已逻辑删除仍占唯一索引），冲突降级跳过刷新；通知已送达仍计入催办人数
        doThrow(new DuplicateKeyException("dup")).when(notifyRecordMapper).insert(any(FlowableNotifyRecord.class));

        int urged = assertDoesNotThrow(() -> service.urge(urgeReq()));

        assertEquals(1, urged);
        verify(notifyRecordMapper, never()).updateNotifyTime(any(), any());
    }
}
