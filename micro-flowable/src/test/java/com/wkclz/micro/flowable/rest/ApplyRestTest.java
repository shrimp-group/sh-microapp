package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.flowable.client.bean.req.ProcInsIdsReq;
import com.wkclz.flowable.client.bean.resp.ActiveTaskResp;
import com.wkclz.flowable.client.bean.resp.InstanceActiveTaskResp;
import com.wkclz.flowable.client.bean.resp.ProcessInstanceResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.flowable.client.flowable.ProcessInstanceClient;
import com.wkclz.flowable.client.flowable.TaskClient;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.entity.FlowableApply;
import com.wkclz.micro.flowable.bean.entity.FlowableProcessDesign;
import com.wkclz.micro.flowable.bean.enums.ApplyStatus;
import com.wkclz.micro.flowable.bean.req.ApplyCreateReq;
import com.wkclz.micro.flowable.bean.req.ApplyPageReq;
import com.wkclz.micro.flowable.bean.resp.ApplyCreateResp;
import com.wkclz.micro.flowable.bean.resp.ApplyInfoResp;
import com.wkclz.micro.flowable.bean.resp.ApplyPageResp;
import com.wkclz.micro.flowable.service.FlowableApplyService;
import com.wkclz.micro.flowable.service.FlowableApprovalService;
import com.wkclz.micro.flowable.service.FlowableNodeConfigService;
import com.wkclz.micro.flowable.service.FlowableProcessDesignService;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.redis.helper.RedisIdGenerator;
import com.wkclz.web.bean.IdReq;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程申请 REST 单元测试（mockStatic 登录态 + mock Service/Client）
 * 覆盖：发起（设计缺失/正常）、分页与当前节点回填、详情、存草稿、草稿提交（权限/状态校验+正常）
 */
@ExtendWith(MockitoExtension.class)
class ApplyRestTest {

    @Mock
    private ProcessInstanceClient instanceClient;
    @Mock
    private TaskClient taskClient;

    @Mock
    private RedisIdGenerator redisIdGenerator;
    @Mock
    private FlowableApplyService applyService;
    @Mock
    private FlowableProcessDesignService designService;
    @Mock
    private FlowableNodeConfigService nodeConfigService;
    @Mock
    private FlowableApprovalService approvalService;

    @InjectMocks
    private ApplyRest rest;

    private MockedStatic<IdentityContext> identity;

    private FlowableProcessDesign design;

    @BeforeEach
    void setUp() {
        FlowableClient client = new FlowableClient(null, null, instanceClient, taskClient, null);
        ReflectionTestUtils.setField(rest, "flowableClient", client);
        design = new FlowableProcessDesign();
        design.setDesignCode("flow_1");
        design.setDesignName("请假流程");
    }

    private void openIdentity() {
        identity = mockStatic(IdentityContext.class);
        identity.when(IdentityContext::getUserCode).thenReturn("U001");
    }

    @AfterEach
    void closeIdentity() {
        if (identity != null) {
            identity.close();
        }
    }

    private ApplyCreateReq createReq() {
        ApplyCreateReq req = new ApplyCreateReq();
        req.setDesignCode("flow_1");
        req.setBusinessType("LEAVE");
        req.setBusinessSummary("请假 3 天");
        req.setBusinessData("{}");
        return req;
    }

    private IdReq idReq(Long id) {
        IdReq req = new IdReq();
        req.setId(id);
        return req;
    }

    private FlowableApply apply(Long id, String status, String procInsId) {
        FlowableApply apply = new FlowableApply();
        apply.setId(id);
        apply.setApplyCode("apply_1");
        apply.setDesignCode("flow_1");
        apply.setStatus(status);
        apply.setProcInsId(procInsId);
        apply.setStartUserId("U001");
        apply.setVersion(1);
        return apply;
    }

    private R<ProcessInstanceResp> startResult() {
        ProcessInstanceResp instanceResp = new ProcessInstanceResp();
        instanceResp.setProcessInstanceId("PI1");
        instanceResp.setDefinitionKey("flow_1");
        return R.ok(instanceResp);
    }

    private ApplyPageResp pageResp(String status, String procInsId, String designCode) {
        ApplyPageResp resp = new ApplyPageResp();
        resp.setStatus(status);
        resp.setProcInsId(procInsId);
        resp.setDesignCode(designCode);
        resp.setStartUserId("U001");
        return resp;
    }

    @Test
    void createShouldThrowWhenDesignMissing() {
        openIdentity();
        when(designService.selectByDesignCode("flow_1")).thenReturn(null);

        assertThrows(ValidationException.class, () -> rest.create(createReq()));
        verify(applyService, never()).insert(any(FlowableApply.class));
    }

    @Test
    void createShouldStartProcessAndFillInstance() {
        openIdentity();
        when(designService.selectByDesignCode("flow_1")).thenReturn(design);
        when(redisIdGenerator.generateIdWithPrefix(FlowableConstants.APPLY_CODE_PREFIX)).thenReturn("apply_1");
        when(applyService.insert(any(FlowableApply.class))).thenAnswer(inv -> {
            FlowableApply arg = inv.getArgument(0);
            arg.setId(1L);
            return 1;
        });
        when(applyService.selectById(1L)).thenReturn(apply(1L, ApplyStatus.RUNNING.name(), null));
        when(instanceClient.start(any(com.wkclz.flowable.client.bean.req.ProcessStartReq.class))).thenReturn(startResult());

        R<ApplyCreateResp> result = rest.create(createReq());

        assertEquals("apply_1", result.getData().getApplyCode());
        assertEquals("PI1", result.getData().getProcInsId());
        // 回填流程实例信息后乐观锁更新
        verify(applyService).updateByIdSelective(any(FlowableApply.class));
        // 记录发起审批意见
        verify(approvalService).insert(any(com.wkclz.micro.flowable.bean.entity.FlowableApproval.class));
    }

    @Test
    void createShouldContinueWhenApprovalRecordFailed() {
        openIdentity();
        when(designService.selectByDesignCode("flow_1")).thenReturn(design);
        when(redisIdGenerator.generateIdWithPrefix(FlowableConstants.APPLY_CODE_PREFIX)).thenReturn("apply_1");
        when(applyService.insert(any(FlowableApply.class))).thenAnswer(inv -> {
            FlowableApply arg = inv.getArgument(0);
            arg.setId(1L);
            return 1;
        });
        when(applyService.selectById(1L)).thenReturn(apply(1L, ApplyStatus.RUNNING.name(), null));
        when(instanceClient.start(any(com.wkclz.flowable.client.bean.req.ProcessStartReq.class))).thenReturn(startResult());
        // 发起意见落库失败不影响主流程
        when(approvalService.insert(any(com.wkclz.micro.flowable.bean.entity.FlowableApproval.class)))
                .thenThrow(new IllegalStateException("db down"));

        R<ApplyCreateResp> result = rest.create(createReq());

        assertEquals("PI1", result.getData().getProcInsId());
    }

    @Test
    void pageShouldShortCircuitWhenNoRunningApply() {
        openIdentity();
        PageData<ApplyPageResp> pageData = PageData.of(List.of(pageResp(ApplyStatus.APPROVED.name(), "PI1", "flow_1")), 1L);
        when(applyService.getApplyPage(any(FlowableApply.class))).thenReturn(pageData);

        R<PageData<ApplyPageResp>> result = rest.page(new ApplyPageReq());

        assertEquals(1, result.getData().getRecords().size());
        // 无运行中申请不触发活动任务查询
        verify(taskClient, never()).activeTaskList(any(ProcInsIdsReq.class));
    }

    @Test
    void pageShouldFillCurrentNodeWhenRunning() {
        openIdentity();
        ApplyPageResp row = pageResp(ApplyStatus.RUNNING.name(), "PI1", "flow_1");
        when(applyService.getApplyPage(any(FlowableApply.class)))
                .thenReturn(PageData.of(List.of(row), 1L));

        InstanceActiveTaskResp assembly = new InstanceActiveTaskResp();
        assembly.setProcessInstanceId("PI1");
        assembly.setCurrentNodeName("部门审批");
        ActiveTaskResp task = new ActiveTaskResp();
        task.setTaskDefinitionKey("task_1");
        task.setAssignee("U9");
        assembly.setTasks(List.of(task));
        doReturn(R.ok(List.of(assembly))).when(taskClient).activeTaskList(any(ProcInsIdsReq.class));

        when(nodeConfigService.groupByDesignCode(any())).thenReturn(java.util.Map.of());
        when(nodeConfigService.calcAssigneeText(any(), any(), any(), any())).thenReturn("U9");

        R<PageData<ApplyPageResp>> result = rest.page(new ApplyPageReq());

        // 引擎受理人优先
        assertEquals("部门审批", result.getData().getRecords().get(0).getCurrentNodeName());
        assertEquals("U9", result.getData().getRecords().get(0).getCurrentAssignee());
    }

    @Test
    void pageShouldSkipWhenAssembliesEmpty() {
        openIdentity();
        when(applyService.getApplyPage(any(FlowableApply.class)))
                .thenReturn(PageData.of(List.of(pageResp(ApplyStatus.RUNNING.name(), "PI1", "flow_1")), 1L));
        // 无活动任务（流程已结束）时直接返回
        doReturn(R.ok(List.of())).when(taskClient).activeTaskList(any(ProcInsIdsReq.class));

        R<PageData<ApplyPageResp>> result = rest.page(new ApplyPageReq());

        assertEquals(null, result.getData().getRecords().get(0).getCurrentNodeName());
        verify(nodeConfigService, never()).groupByDesignCode(any());
    }

    @Test
    void pageShouldKeepRowWhenAssemblyMissing() {
        openIdentity();
        ApplyPageResp matched = pageResp(ApplyStatus.RUNNING.name(), "PI1", "flow_1");
        ApplyPageResp unmatched = pageResp(ApplyStatus.RUNNING.name(), "PI2", "flow_1");
        when(applyService.getApplyPage(any(FlowableApply.class)))
                .thenReturn(PageData.of(List.of(matched, unmatched), 2L));

        InstanceActiveTaskResp assembly = new InstanceActiveTaskResp();
        assembly.setProcessInstanceId("PI1");
        assembly.setCurrentNodeName("部门审批");
        assembly.setTasks(List.of());
        doReturn(R.ok(List.of(assembly))).when(taskClient).activeTaskList(any(ProcInsIdsReq.class));
        when(nodeConfigService.groupByDesignCode(any())).thenReturn(java.util.Map.of());

        R<PageData<ApplyPageResp>> result = rest.page(new ApplyPageReq());

        // 无活动任务的行跳过回填，保持 null
        assertEquals("部门审批", result.getData().getRecords().get(0).getCurrentNodeName());
        assertEquals(null, result.getData().getRecords().get(1).getCurrentNodeName());
    }

    @Test
    void infoShouldThrowWhenApplyMissing() {
        when(applyService.selectInfoById(9L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> rest.info(idReq(9L)));
    }

    @Test
    void infoShouldFillCurrentNodeWhenRunning() {
        ApplyInfoResp resp = new ApplyInfoResp();
        resp.setId(1L);
        resp.setStatus(ApplyStatus.RUNNING.name());
        resp.setProcInsId("PI1");
        resp.setDesignCode("flow_1");
        resp.setStartUserId("U001");
        when(applyService.selectInfoById(1L)).thenReturn(resp);

        InstanceActiveTaskResp assembly = new InstanceActiveTaskResp();
        assembly.setProcessInstanceId("PI1");
        assembly.setCurrentNodeName("部门审批");
        assembly.setTasks(new java.util.ArrayList<>());
        doReturn(R.ok(List.of(assembly))).when(taskClient).activeTaskList(any(ProcInsIdsReq.class));

        when(nodeConfigService.groupByDesignCode(any())).thenReturn(java.util.Map.of());

        openIdentity();
        R<ApplyInfoResp> result = rest.info(idReq(1L));

        assertEquals("部门审批", result.getData().getCurrentNodeName());
        // 任务列表为空，审批人为占位符
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER, result.getData().getCurrentAssignee());
    }

    @Test
    void createDraftShouldThrowWhenDesignMissing() {
        openIdentity();
        when(designService.selectByDesignCode("flow_1")).thenReturn(null);

        assertThrows(ValidationException.class, () -> rest.createDraft(createReq()));
    }

    @Test
    void createDraftShouldSaveWithDraftStatus() {
        openIdentity();
        when(designService.selectByDesignCode("flow_1")).thenReturn(design);
        when(redisIdGenerator.generateIdWithPrefix(FlowableConstants.APPLY_CODE_PREFIX)).thenReturn("apply_2");
        when(applyService.insert(any(FlowableApply.class))).thenAnswer(inv -> {
            FlowableApply arg = inv.getArgument(0);
            assertEquals(ApplyStatus.DRAFT.name(), arg.getStatus());
            return 1;
        });

        R<ApplyCreateResp> result = rest.createDraft(createReq());

        assertEquals("apply_2", result.getData().getApplyCode());
        assertNotNull(result.getData());
    }

    @Test
    void submitShouldThrowWhenApplyMissing() {
        openIdentity();
        when(applyService.selectById(1L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> rest.submit(idReq(1L)));
    }

    @Test
    void submitShouldThrowWhenStatusNotDraft() {
        openIdentity();
        when(applyService.selectById(1L)).thenReturn(apply(1L, ApplyStatus.RUNNING.name(), null));

        assertThrows(ValidationException.class, () -> rest.submit(idReq(1L)));
    }

    @Test
    void submitShouldThrowWhenNotOwner() {
        openIdentity();
        FlowableApply other = apply(1L, ApplyStatus.DRAFT.name(), null);
        other.setStartUserId("U999");
        when(applyService.selectById(1L)).thenReturn(other);

        assertThrows(ValidationException.class, () -> rest.submit(idReq(1L)));
    }

    @Test
    void submitShouldThrowWhenDesignMissing() {
        openIdentity();
        when(applyService.selectById(1L)).thenReturn(apply(1L, ApplyStatus.DRAFT.name(), null));
        when(designService.selectByDesignCode("flow_1")).thenReturn(null);

        assertThrows(ValidationException.class, () -> rest.submit(idReq(1L)));
    }

    @Test
    void submitShouldStartProcessAndRun() {
        openIdentity();
        when(applyService.selectById(1L)).thenReturn(apply(1L, ApplyStatus.DRAFT.name(), null));
        when(designService.selectByDesignCode("flow_1")).thenReturn(design);
        when(instanceClient.start(any(com.wkclz.flowable.client.bean.req.ProcessStartReq.class))).thenReturn(startResult());

        R<ApplyCreateResp> result = rest.submit(idReq(1L));

        assertEquals("PI1", result.getData().getProcInsId());
        verify(applyService).updateByIdSelective(any(FlowableApply.class));
        verify(approvalService).insert(any(com.wkclz.micro.flowable.bean.entity.FlowableApproval.class));
    }
}
