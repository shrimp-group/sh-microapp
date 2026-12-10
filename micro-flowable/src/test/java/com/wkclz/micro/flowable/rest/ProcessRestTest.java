package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.flowable.client.bean.resp.ProcessDefPageResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.flowable.client.flowable.ProcessDefinitionClient;
import com.wkclz.flowable.client.flowable.ProcessDeployClient;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.entity.FlowableCategory;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.entity.FlowableProcess;
import com.wkclz.micro.flowable.bean.entity.FlowableProcessVersion;
import com.wkclz.micro.flowable.bean.req.ProcessCleanupReq;
import com.wkclz.micro.flowable.bean.req.ProcessDeployReq;
import com.wkclz.micro.flowable.bean.req.ProcessInfoReq;
import com.wkclz.micro.flowable.bean.req.ProcessUpdateReq;
import com.wkclz.micro.flowable.bean.req.ProcessUploadReq;
import com.wkclz.micro.flowable.bean.req.ProcessVersionListReq;
import com.wkclz.micro.flowable.bean.resp.ProcessDeployResp;
import com.wkclz.micro.flowable.bean.resp.ProcessInfoResp;
import com.wkclz.micro.flowable.bean.resp.ProcessUploadResp;
import com.wkclz.micro.flowable.bean.resp.ProcessVersionResp;
import com.wkclz.micro.flowable.service.FlowableCategoryService;
import com.wkclz.micro.flowable.service.FlowableNodeConfigService;
import com.wkclz.micro.flowable.service.FlowableProcessService;
import com.wkclz.micro.flowable.service.FlowableProcessVersionService;
import com.wkclz.redis.helper.RedisIdGenerator;
import com.wkclz.redis.helper.RedisLock;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程管理 REST 单元测试（mock Service/Client，BPMN 归一化走真实服务逻辑）
 * 覆盖：分页/详情（版本解析与节点回填）、创建（主表+草稿版本行+节点同步）、
 * 保存（主表乐观锁/草稿更新/无草稿从已发布继承）、删除级联、部署（状态翻转+回写）、
 * 旧版本清理（本地置 DISABLED）、版本历史
 */
@ExtendWith(MockitoExtension.class)
class ProcessRestTest {

    private static final String XML = """
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL" targetNamespace="ns">
              <process id="old_id" name="旧名" isExecutable="true" />
            </definitions>
            """;

    @Mock
    private ProcessDeployClient deployClient;
    @Mock
    private ProcessDefinitionClient definitionClient;

    @Mock
    private RedisIdGenerator redisIdGenerator;
    @Mock
    private RedisLock redisLock;
    @Mock
    private FlowableCategoryService categoryService;
    @Mock
    private FlowableProcessService processService;
    @Mock
    private FlowableProcessVersionService versionService;
    @Mock
    private FlowableNodeConfigService nodeConfigService;

    @InjectMocks
    private ProcessRest rest;

    @BeforeEach
    void setUp() {
        FlowableClient client = new FlowableClient(deployClient, definitionClient, null, null, null);
        ReflectionTestUtils.setField(rest, "flowableClient", client);
    }

    private FlowableProcess process() {
        FlowableProcess process = new FlowableProcess();
        process.setId(1L);
        process.setProcessCode("flow_1");
        process.setProcessName("旧名");
        process.setCategory("CAT_1");
        process.setVersion(2);
        return process;
    }

    private FlowableProcessVersion version(long id, int no, String status) {
        FlowableProcessVersion v = new FlowableProcessVersion();
        v.setId(id);
        v.setProcessCode("flow_1");
        v.setProcessVersion(no);
        v.setStatus(status);
        v.setXmlContent(XML);
        v.setVersion(5);
        return v;
    }

    @Test
    void pageShouldDelegateToService() {
        when(processService.getProcessPage(any())).thenReturn(PageData.of(List.of(), 0L));

        assertEquals(0, rest.page(new com.wkclz.micro.flowable.bean.req.ProcessPageReq()).getData().getRecords().size());
    }

    @Test
    void infoShouldThrowWhenProcessMissing() {
        when(processService.selectById(9L)).thenReturn(null);

        ProcessInfoReq req = new ProcessInfoReq();
        req.setId(9L);
        assertThrows(ValidationException.class, () -> rest.info(req));
    }

    @Test
    void infoShouldThrowWhenNoVersion() {
        when(processService.selectById(1L)).thenReturn(process());
        when(versionService.selectDraft("flow_1")).thenReturn(null);
        when(versionService.selectLatestPublished("flow_1")).thenReturn(null);

        ProcessInfoReq req = new ProcessInfoReq();
        req.setId(1L);
        assertThrows(ValidationException.class, () -> rest.info(req));
    }

    @Test
    void infoShouldPreferDraftAndFillVersionFields() {
        when(processService.selectById(1L)).thenReturn(process());
        when(versionService.selectDraft("flow_1")).thenReturn(version(10L, 3, "DRAFT"));
        when(nodeConfigService.selectByProcessCodeAndVersion("flow_1", 3)).thenReturn(List.of(new FlowableNodeConfig()));
        FlowableCategory category = new FlowableCategory();
        category.setCategoryName("请假类");
        when(categoryService.selectByEntity(any(FlowableCategory.class))).thenReturn(List.of(category));

        ProcessInfoReq req = new ProcessInfoReq();
        req.setId(1L);
        R<ProcessInfoResp> result = rest.info(req);

        assertEquals(3, result.getData().getProcessVersion());
        assertEquals("DRAFT", result.getData().getStatus());
        assertEquals("请假类", result.getData().getCategoryName());
        assertEquals(1, result.getData().getNodes().size());
        assertEquals(10L, result.getData().getVersionRowId());
        assertEquals(5, result.getData().getVersionRowVersion());
    }

    @Test
    void infoShouldUseExplicitVersionWhenPresent() {
        when(processService.selectById(1L)).thenReturn(process());
        when(versionService.selectByProcessCodeAndVersion("flow_1", 1)).thenReturn(version(11L, 1, "DEPLOYED"));
        when(nodeConfigService.selectByProcessCodeAndVersion("flow_1", 1)).thenReturn(List.of());

        ProcessInfoReq req = new ProcessInfoReq();
        req.setId(1L);
        req.setProcessVersion(1);
        R<ProcessInfoResp> result = rest.info(req);

        assertEquals(1, result.getData().getProcessVersion());
        assertEquals("DEPLOYED", result.getData().getStatus());
    }

    @Test
    void createShouldNormalizeAndSyncNodes() {
        when(redisIdGenerator.generateIdWithPrefix(FlowableConstants.PROCESS_CODE_PREFIX)).thenReturn("flow_1");
        when(processService.normalizeProcess(any(), eq("flow_1"), eq("新流程"))).thenReturn(XML);
        doAnswer(inv -> {
            FlowableProcess arg = inv.getArgument(0);
            arg.setId(1L);
            return 1;
        }).when(processService).insert(any(FlowableProcess.class));
        ProcessUploadReq req = new ProcessUploadReq();
        req.setProcessName("新流程");
        req.setCategory("CAT_1");
        req.setXmlContent(XML);

        R<ProcessUploadResp> result = rest.create(req);

        assertEquals("flow_1", result.getData().getProcessCode());
        assertEquals(1, result.getData().getProcessVersion());
        // 主表 + 初始草稿版本行（version=1）
        verify(processService).insert(any(FlowableProcess.class));
        verify(versionService).insert(argThat(v -> Integer.valueOf(1).equals(v.getProcessVersion())
                && "DRAFT".equals(v.getStatus())));
        verify(nodeConfigService).syncFromXml("flow_1", 1, XML);
    }

    @Test
    void updateShouldThrowWhenMainOptimisticLockConflict() {
        when(processService.selectById(1L)).thenReturn(process());
        when(processService.updateByIdSelective(any(FlowableProcess.class))).thenReturn(0);
        ProcessUpdateReq req = new ProcessUpdateReq();
        req.setId(1L);
        req.setVersion(3);
        req.setProcessName("新名");

        assertThrows(ValidationException.class, () -> rest.update(req));
    }

    @Test
    void updateShouldUpdateDraftWhenXmlChanged() {
        FlowableProcess stored = process();
        when(processService.selectById(1L)).thenReturn(stored);
        when(processService.updateByIdSelective(any(FlowableProcess.class))).thenReturn(1);
        FlowableProcessVersion draft = version(10L, 3, "DRAFT");
        when(versionService.selectDraft("flow_1")).thenReturn(draft);
        when(processService.normalizeProcess(any(), eq("flow_1"), eq("新名")))
                .thenReturn(XML.replace("old_id", "flow_1"));
        when(versionService.updateByIdSelective(any(FlowableProcessVersion.class))).thenReturn(1);
        ProcessUpdateReq req = new ProcessUpdateReq();
        req.setId(1L);
        req.setVersion(3);
        req.setDraftRowVersion(5);
        req.setProcessName("新名");
        req.setXmlContent(XML.replace("old_id", "new_id"));

        assertEquals(1, rest.update(req).getData());

        // 主表名称更新 + 草稿行乐观锁更新 + 节点差量同步
        verify(processService).updateByIdSelective(any(FlowableProcess.class));
        verify(versionService).updateByIdSelective(argThat(v -> Long.valueOf(10L).equals(v.getId())
                && Integer.valueOf(5).equals(v.getVersion())));
        verify(nodeConfigService).syncFromXml("flow_1", 3, XML.replace("old_id", "flow_1"));
    }

    @Test
    void updateShouldThrowWhenDraftRowVersionMissing() {
        when(processService.selectById(1L)).thenReturn(process());
        when(versionService.selectDraft("flow_1")).thenReturn(version(10L, 3, "DRAFT"));
        ProcessUpdateReq req = new ProcessUpdateReq();
        req.setId(1L);
        req.setVersion(3);
        req.setXmlContent(XML);

        assertThrows(ValidationException.class, () -> rest.update(req));
    }

    @Test
    void updateShouldCreateDraftFromPublishedWhenNoDraft() {
        FlowableProcess stored = process();
        when(processService.selectById(1L)).thenReturn(stored);
        when(versionService.selectDraft("flow_1")).thenReturn(null);
        when(versionService.nextDraftVersion("flow_1")).thenReturn(4);
        FlowableProcessVersion published = version(11L, 3, "DEPLOYED");
        when(versionService.selectLatestPublished("flow_1")).thenReturn(published);
        // processService 为 mock，归一化显式打桩（effectiveName 取主表名称）
        when(processService.normalizeProcess(any(), eq("flow_1"), eq("旧名"))).thenReturn(XML.replace("old_id", "flow_1"));

        ProcessUpdateReq req = new ProcessUpdateReq();
        req.setId(1L);
        req.setVersion(3);
        req.setXmlContent(XML.replace("old_id", "new_id"));

        assertEquals(1, rest.update(req).getData());

        // 从最新已发布版本复制节点配置到新草稿版本
        verify(nodeConfigService).copyToVersion("flow_1", 3, 4);
        verify(versionService).insert(argThat(v -> Integer.valueOf(4).equals(v.getProcessVersion())
                && "DRAFT".equals(v.getStatus())));
        verify(nodeConfigService).syncFromXml(eq("flow_1"), eq(4), anyString());
    }

    @Test
    void updateShouldSkipDraftOpsWhenNothingDraftChanged() {
        when(processService.selectById(1L)).thenReturn(process());
        ProcessUpdateReq req = new ProcessUpdateReq();
        req.setId(1L);
        req.setVersion(3);

        assertEquals(0, rest.update(req).getData());

        verify(versionService, never()).selectDraft(any());
        verify(nodeConfigService, never()).syncFromXml(any(), anyInt(), any());
    }

    @Test
    void removeShouldCascadeVersionsAndNodes() {
        when(processService.selectById(1L)).thenReturn(process());
        doReturn(1).when(processService).deleteById(any(FlowableProcess.class));
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        assertEquals(1, rest.remove(req).getData());

        verify(nodeConfigService).deleteByProcessCode("flow_1");
        verify(versionService).deleteByProcessCode("flow_1");
    }

    @Test
    void deployShouldThrowWhenNoDraft() {
        when(processService.selectById(1L)).thenReturn(process());
        when(versionService.selectDraft("flow_1")).thenReturn(null);
        ProcessDeployReq req = new ProcessDeployReq();
        req.setId(1L);

        assertThrows(ValidationException.class, () -> rest.deploy(req));
    }

    @Test
    void deployShouldNormalizeCategoryAndFlipDraftStatus() {
        doReturn("lock-request-id").when(redisLock).tryLock(anyString(), anyLong(), any());
        FlowableProcess stored = process();
        when(processService.selectById(1L)).thenReturn(stored);
        FlowableProcessVersion draft = version(10L, 3, "DRAFT");
        when(versionService.selectDraft("flow_1")).thenReturn(draft);
        when(processService.normalizeCategory(any(), eq("CAT_1"))).thenReturn(XML);
        when(versionService.updateByIdSelective(any(FlowableProcessVersion.class))).thenReturn(1);
        com.wkclz.flowable.client.bean.resp.ProcessDeployResp deployResp = new com.wkclz.flowable.client.bean.resp.ProcessDeployResp();
        deployResp.setDeployId("9");
        deployResp.setProcDefId("PD1");
        doReturn(R.ok(deployResp)).when(deployClient).deploy(any(com.wkclz.flowable.client.bean.req.ProcessDeployReq.class));
        ProcessDeployReq req = new ProcessDeployReq();
        req.setId(1L);

        R<ProcessDeployResp> result = rest.deploy(req);

        assertEquals("9", result.getData().getDeployId());
        assertEquals("PD1", result.getData().getProcDefId());
        assertEquals(3, result.getData().getProcessVersion());
        // 草稿行状态翻转 + 部署信息回写
        verify(versionService).updateByIdSelective(argThat(v -> Long.valueOf(10L).equals(v.getId())
                && "DEPLOYED".equals(v.getStatus())
                && "9".equals(v.getDeployId())
                && "PD1".equals(v.getProcDefId())));
        // 主表不再回写部署信息
        verify(processService, never()).updateByIdSelective(any(FlowableProcess.class));
    }

    @Test
    void deployShouldThrowWhenEngineReturnInvalid() {
        doReturn("lock-request-id").when(redisLock).tryLock(anyString(), anyLong(), any());
        when(processService.selectById(1L)).thenReturn(process());
        when(versionService.selectDraft("flow_1")).thenReturn(version(10L, 3, "DRAFT"));
        com.wkclz.flowable.client.bean.resp.ProcessDeployResp deployResp = new com.wkclz.flowable.client.bean.resp.ProcessDeployResp();
        doReturn(R.ok(deployResp)).when(deployClient).deploy(any(com.wkclz.flowable.client.bean.req.ProcessDeployReq.class));
        ProcessDeployReq req = new ProcessDeployReq();
        req.setId(1L);

        assertThrows(ValidationException.class, () -> rest.deploy(req));
    }

    @Test
    void removeOldVersionsShouldSkipWhenNoDefinition() {
        when(processService.selectById(1L)).thenReturn(process());
        // 空 records：无已部署版本直接跳过
        PageData<ProcessDefPageResp> page = PageData.of(List.of(), 0L);
        doReturn(R.ok(page)).when(definitionClient).page(any(com.wkclz.flowable.client.bean.req.ProcessDefPageReq.class));
        ProcessCleanupReq req = new ProcessCleanupReq();
        req.setId(1L);

        assertEquals(0, rest.removeOldVersions(req).getData());
        verify(deployClient, never()).remove(any(RemoveReq.class), eq(false));
    }

    @Test
    void removeOldVersionsShouldSkipWhenNoOldVersion() {
        when(processService.selectById(1L)).thenReturn(process());
        ProcessDefPageResp newest = new ProcessDefPageResp();
        newest.setDeployId("9");
        newest.setVersion(3);
        doReturn(R.ok(PageData.of(List.of(newest), 1L)))
                .when(definitionClient).page(any(com.wkclz.flowable.client.bean.req.ProcessDefPageReq.class));
        ProcessCleanupReq req = new ProcessCleanupReq();
        req.setId(1L);

        assertEquals(0, rest.removeOldVersions(req).getData());
        verify(deployClient, never()).remove(any(RemoveReq.class), eq(false));
    }

    @Test
    void removeOldVersionsShouldRemoveAscAndDisableLocal() {
        when(processService.selectById(1L)).thenReturn(process());
        ProcessDefPageResp v3 = new ProcessDefPageResp();
        v3.setDeployId("3");
        v3.setVersion(3);
        ProcessDefPageResp v1 = new ProcessDefPageResp();
        v1.setDeployId("1");
        v1.setVersion(1);
        ProcessDefPageResp v2 = new ProcessDefPageResp();
        v2.setDeployId("2");
        v2.setVersion(2);
        doReturn(R.ok(PageData.of(List.of(v3, v1, v2), 3L)))
                .when(definitionClient).page(any(com.wkclz.flowable.client.bean.req.ProcessDefPageReq.class));
        // 本地版本行：v1/v2 命中被清理 deployId → 置 DISABLED
        FlowableProcessVersion local1 = version(21L, 1, "DEPLOYED");
        local1.setDeployId("1");
        FlowableProcessVersion local2 = version(22L, 2, "DEPLOYED");
        local2.setDeployId("2");
        FlowableProcessVersion draft = version(23L, 4, "DRAFT");
        when(versionService.listByProcessCode("flow_1")).thenReturn(List.of(local1, local2, draft));
        ProcessCleanupReq req = new ProcessCleanupReq();
        req.setId(1L);
        req.setCascade(true);

        assertEquals(2, rest.removeOldVersions(req).getData());

        // 旧版本按版本升序删除，级联开关透传
        verify(deployClient).remove(argThat(r -> Long.valueOf(1L).equals(r.getId())), eq(true));
        verify(deployClient).remove(argThat(r -> Long.valueOf(2L).equals(r.getId())), eq(true));
        // 本地 v1/v2 置 DISABLED，草稿不动
        verify(versionService).updateByIdSelective(argThat(v -> Long.valueOf(21L).equals(v.getId())
                && "DISABLED".equals(v.getStatus())));
        verify(versionService).updateByIdSelective(argThat(v -> Long.valueOf(22L).equals(v.getId())
                && "DISABLED".equals(v.getStatus())));
        verify(versionService, never()).updateByIdSelective(argThat(v ->
                Long.valueOf(23L).equals(v.getId())));
    }

    @Test
    void removeOldVersionsShouldThrowWhenDeployIdNotNumber() {
        when(processService.selectById(1L)).thenReturn(process());
        ProcessDefPageResp v1 = new ProcessDefPageResp();
        v1.setDeployId("not-a-number");
        v1.setVersion(1);
        ProcessDefPageResp v2 = new ProcessDefPageResp();
        v2.setDeployId("2");
        v2.setVersion(2);
        doReturn(R.ok(PageData.of(List.of(v1, v2), 2L)))
                .when(definitionClient).page(any(com.wkclz.flowable.client.bean.req.ProcessDefPageReq.class));
        ProcessCleanupReq req = new ProcessCleanupReq();
        req.setId(1L);

        assertThrows(ValidationException.class, () -> rest.removeOldVersions(req));
    }

    @Test
    void versionListShouldDelegateAndSort() {
        when(versionService.listByProcessCode("flow_1")).thenReturn(List.of(version(12L, 3, "DEPLOYED")));

        ProcessVersionListReq req = new ProcessVersionListReq();
        req.setProcessCode("flow_1");
        R<List<ProcessVersionResp>> result = rest.versionList(req);

        assertEquals(1, result.getData().size());
        assertEquals(3, result.getData().get(0).getProcessVersion());
    }
}
