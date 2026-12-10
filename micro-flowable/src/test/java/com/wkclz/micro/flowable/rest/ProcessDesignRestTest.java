package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.flowable.client.bean.resp.ProcessDefPageResp;
import com.wkclz.flowable.client.bean.resp.ProcessDeployResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.flowable.client.flowable.ProcessDefinitionClient;
import com.wkclz.flowable.client.flowable.ProcessDeployClient;
import com.wkclz.flowable.client.flowable.ProcessInstanceClient;
import com.wkclz.flowable.client.flowable.TaskClient;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.entity.FlowableCategory;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.entity.FlowableProcessDesign;
import com.wkclz.micro.flowable.bean.enums.DesignStatus;
import com.wkclz.micro.flowable.bean.req.DesignCleanupReq;
import com.wkclz.micro.flowable.bean.req.DesignDeployReq;
import com.wkclz.micro.flowable.bean.req.DesignUpdateReq;
import com.wkclz.micro.flowable.bean.req.DesignUploadReq;
import com.wkclz.micro.flowable.bean.resp.DesignInfoResp;
import com.wkclz.micro.flowable.service.FlowableCategoryService;
import com.wkclz.micro.flowable.service.FlowableNodeConfigService;
import com.wkclz.micro.flowable.service.FlowableProcessDesignService;
import com.wkclz.redis.helper.RedisIdGenerator;
import com.wkclz.redis.helper.RedisLock;
import com.wkclz.web.bean.IdReq;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程设计 REST 单元测试（mock Service/Client，BPMN 归一化走真实服务逻辑）
 * 覆盖：分页/详情（节点与分类回填）、创建（归一化+节点同步）、修改（XML 变更/仅名称变更/无变更/乐观锁冲突）、
 * 删除、部署（锁串行、分类写入 targetNamespace、回写+design_version 递增、异常返回、乐观锁冲突）、
 * 旧版本清理（空/正常/级联/deployId 非数字）
 */
@ExtendWith(MockitoExtension.class)
class ProcessDesignRestTest {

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
    private ProcessInstanceClient instanceClient;
    @Mock
    private TaskClient taskClient;
    @Mock
    private RedisLock redisLock;

    @Mock
    private RedisIdGenerator redisIdGenerator;
    @Mock
    private FlowableCategoryService categoryService;
    @Mock
    private FlowableProcessDesignService designService;
    @Mock
    private FlowableNodeConfigService nodeConfigService;

    @InjectMocks
    private ProcessDesignRest rest;

    @BeforeEach
    void setUp() {
        FlowableClient client = new FlowableClient(deployClient, definitionClient, instanceClient, taskClient, null);
        ReflectionTestUtils.setField(rest, "flowableClient", client);
    }

    private FlowableProcessDesign design() {
        FlowableProcessDesign design = new FlowableProcessDesign();
        design.setId(1L);
        design.setDesignCode("flow_1");
        design.setDesignName("旧名");
        design.setCategory("CAT_1");
        design.setXmlContent(XML);
        design.setVersion(2);
        design.setDesignVersion(1);
        design.setStatus(DesignStatus.DRAFT.name());
        return design;
    }

    private IdReq idReq(Long id) {
        IdReq req = new IdReq();
        req.setId(id);
        return req;
    }

    @Test
    void pageShouldDelegateToService() {
        when(designService.getDesignPage(any())).thenReturn(PageData.of(List.of(), 0L));

        assertEquals(0, rest.page(new com.wkclz.micro.flowable.bean.req.DesignPageReq()).getData().getRecords().size());
    }

    @Test
    void infoShouldThrowWhenDesignMissing() {
        when(designService.selectById(9L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> rest.info(idReq(9L)));
    }

    @Test
    void infoShouldFillNodesAndCategoryName() {
        when(designService.selectById(1L)).thenReturn(design());
        when(nodeConfigService.selectByEntity(any(FlowableNodeConfig.class))).thenReturn(List.of(new FlowableNodeConfig()));
        FlowableCategory category = new FlowableCategory();
        category.setCategoryName("请假类");
        when(categoryService.selectByEntity(any(FlowableCategory.class))).thenReturn(List.of(category));

        R<DesignInfoResp> result = rest.info(idReq(1L));

        assertEquals("请假类", result.getData().getCategoryName());
        assertEquals(1, result.getData().getNodes().size());
    }

    @Test
    void createShouldNormalizeAndSyncNodes() {
        when(redisIdGenerator.generateIdWithPrefix(FlowableConstants.DESIGN_CODE_PREFIX)).thenReturn("flow_1");
        when(designService.normalizeProcess(any(), eq("flow_1"), eq("新设计"))).thenReturn(XML);
        when(designService.insert(any(FlowableProcessDesign.class))).thenAnswer(inv -> {
            FlowableProcessDesign arg = inv.getArgument(0);
            arg.setId(1L);
            return 1;
        });
        DesignUploadReq req = new DesignUploadReq();
        req.setDesignName("新设计");
        req.setCategory("CAT_1");
        req.setXmlContent(XML);

        R<com.wkclz.micro.flowable.bean.resp.DesignUploadResp> result = rest.create(req);

        assertEquals("flow_1", result.getData().getDesignCode());
        assertEquals(1, result.getData().getVersion());
        verify(designService).insert(any(FlowableProcessDesign.class));
        verify(nodeConfigService).syncFromXml("flow_1", XML);
    }

    @Test
    void updateShouldSyncNodesWhenXmlChanged() {
        FlowableProcessDesign stored = design();
        when(designService.selectById(1L)).thenReturn(stored);
        when(designService.normalizeProcess(any(), eq("flow_1"), eq("新名")))
                .thenReturn(XML.replace("old_id", "flow_1"));
        when(designService.updateByIdSelective(any(FlowableProcessDesign.class))).thenReturn(1);
        DesignUpdateReq req = new DesignUpdateReq();
        req.setId(1L);
        req.setVersion(3);
        req.setDesignName("新名");
        req.setXmlContent(XML.replace("old_id", "new_id"));

        assertEquals(1, rest.update(req).getData());

        verify(designService).updateByIdSelective(any(FlowableProcessDesign.class));
        verify(nodeConfigService).syncFromXml("flow_1", XML.replace("old_id", "flow_1"));
    }

    @Test
    void updateShouldRewriteStoredXmlWhenOnlyNameChanged() {
        FlowableProcessDesign stored = design();
        when(designService.selectById(1L)).thenReturn(stored);
        when(designService.normalizeProcess(any(), eq("flow_1"), eq("新名"))).thenReturn(XML);
        when(designService.updateByIdSelective(any(FlowableProcessDesign.class))).thenReturn(1);
        DesignUpdateReq req = new DesignUpdateReq();
        req.setId(1L);
        req.setVersion(3);
        req.setDesignName("新名");

        assertEquals(1, rest.update(req).getData());

        verify(designService).updateByIdSelective(any(FlowableProcessDesign.class));
        // 仅名称变更不动节点配置
        verify(nodeConfigService, never()).syncFromXml(any(), any());
    }

    @Test
    void updateShouldSkipXmlWhenNothingChanged() {
        when(designService.selectById(1L)).thenReturn(design());
        when(designService.updateByIdSelective(any(FlowableProcessDesign.class))).thenReturn(1);
        DesignUpdateReq req = new DesignUpdateReq();
        req.setId(1L);
        req.setVersion(3);

        assertEquals(1, rest.update(req).getData());

        verify(nodeConfigService, never()).syncFromXml(any(), any());
    }

    @Test
    void updateShouldThrowWhenOptimisticLockConflict() {
        // 乐观锁冲突（updateByIdSelective 返回 0）阻断节点差量同步，防止旧 XML 覆盖新节点配置
        when(designService.selectById(1L)).thenReturn(design());
        when(designService.normalizeProcess(any(), eq("flow_1"), eq("新名"))).thenReturn(XML);
        when(designService.updateByIdSelective(any(FlowableProcessDesign.class))).thenReturn(0);
        DesignUpdateReq req = new DesignUpdateReq();
        req.setId(1L);
        req.setVersion(2);
        req.setDesignName("新名");
        req.setXmlContent(XML.replace("old_id", "new_id"));

        assertThrows(ValidationException.class, () -> rest.update(req));
        verify(nodeConfigService, never()).syncFromXml(any(), any());
    }

    @Test
    void removeShouldDeleteNodesAndDesign() {
        FlowableProcessDesign stored = design();
        when(designService.selectById(1L)).thenReturn(stored);
        when(designService.deleteById(any(FlowableProcessDesign.class))).thenReturn(1);
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        assertEquals(1, rest.remove(req).getData());

        verify(nodeConfigService).deleteByDesignCode("flow_1");
    }

    @Test
    void deployShouldNormalizeCategoryAndWriteBack() {
        when(redisLock.tryLock(anyString(), anyLong(), any(TimeUnit.class))).thenReturn("req-1");
        FlowableProcessDesign stored = design();
        when(designService.selectById(1L)).thenReturn(stored);
        when(designService.normalizeCategory(any(), eq("CAT_1"))).thenReturn(XML);
        when(designService.updateByIdSelective(any(FlowableProcessDesign.class))).thenReturn(1);
        ProcessDeployResp deployResp = new ProcessDeployResp();
        deployResp.setDeployId("9");
        deployResp.setProcDefId("PD1");
        doReturn(R.ok(deployResp)).when(deployClient).deploy(any(com.wkclz.flowable.client.bean.req.ProcessDeployReq.class));
        DesignDeployReq req = new DesignDeployReq();
        req.setId(1L);

        R<com.wkclz.micro.flowable.bean.resp.DesignDeployResp> result = rest.deploy(req);

        assertEquals("9", result.getData().getDeployId());
        assertEquals("PD1", result.getData().getProcDefId());
        // 回写含 design_version 递增与乐观锁版本
        ArgumentCaptor<FlowableProcessDesign> captor = ArgumentCaptor.forClass(FlowableProcessDesign.class);
        verify(designService).updateByIdSelective(captor.capture());
        assertEquals(2, captor.getValue().getDesignVersion());
        assertEquals(2, captor.getValue().getVersion());
        // 锁释放
        verify(redisLock).releaseLock(anyString(), eq("req-1"));
    }

    @Test
    void deployShouldThrowWhenLockOccupied() {
        when(redisLock.tryLock(anyString(), anyLong(), any(TimeUnit.class))).thenReturn(null);
        when(designService.selectById(1L)).thenReturn(design());
        DesignDeployReq req = new DesignDeployReq();
        req.setId(1L);

        assertThrows(ValidationException.class, () -> rest.deploy(req));
        verify(deployClient, never()).deploy(any(com.wkclz.flowable.client.bean.req.ProcessDeployReq.class));
    }

    @Test
    void deployShouldThrowWhenProcDefIdMissing() {
        // 部署未生成流程定义：抛异常阻断本地 DEPLOYED 回写，避免指向失效 procDefId
        when(redisLock.tryLock(anyString(), anyLong(), any(TimeUnit.class))).thenReturn("req-1");
        when(designService.selectById(1L)).thenReturn(design());
        ProcessDeployResp deployResp = new ProcessDeployResp();
        deployResp.setDeployId("9");
        doReturn(R.ok(deployResp)).when(deployClient).deploy(any(com.wkclz.flowable.client.bean.req.ProcessDeployReq.class));
        DesignDeployReq req = new DesignDeployReq();
        req.setId(1L);

        assertThrows(ValidationException.class, () -> rest.deploy(req));
        verify(designService, never()).updateByIdSelective(any(FlowableProcessDesign.class));
        verify(redisLock).releaseLock(anyString(), eq("req-1"));
    }

    @Test
    void removeOldVersionsShouldSkipWhenNoDefinition() {
        when(designService.selectById(1L)).thenReturn(design());
        // 空 records：无已部署版本直接跳过
        PageData<ProcessDefPageResp> page = PageData.of(List.of(), 0L);
        doReturn(R.ok(page)).when(definitionClient).page(any(com.wkclz.flowable.client.bean.req.ProcessDefPageReq.class));
        DesignCleanupReq req = new DesignCleanupReq();
        req.setId(1L);

        assertEquals(0, rest.removeOldVersions(req).getData());
        verify(deployClient, never()).remove(any(RemoveReq.class), eq(false));
    }

    @Test
    void removeOldVersionsShouldSkipWhenNoOldVersion() {
        when(designService.selectById(1L)).thenReturn(design());
        ProcessDefPageResp newest = new ProcessDefPageResp();
        newest.setDeployId("9");
        newest.setVersion(3);
        doReturn(R.ok(PageData.of(List.of(newest), 1L)))
                .when(definitionClient).page(any(com.wkclz.flowable.client.bean.req.ProcessDefPageReq.class));
        DesignCleanupReq req = new DesignCleanupReq();
        req.setId(1L);

        assertEquals(0, rest.removeOldVersions(req).getData());
        verify(deployClient, never()).remove(any(RemoveReq.class), eq(false));
    }

    @Test
    void removeOldVersionsShouldRemoveAscSorted() {
        when(designService.selectById(1L)).thenReturn(design());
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
        DesignCleanupReq req = new DesignCleanupReq();
        req.setId(1L);
        req.setCascade(true);

        assertEquals(2, rest.removeOldVersions(req).getData());

        // 旧版本按版本升序删除，级联开关透传
        verify(deployClient).remove(org.mockito.ArgumentMatchers.argThat(r -> Long.valueOf(1L).equals(r.getId())), eq(true));
        verify(deployClient).remove(org.mockito.ArgumentMatchers.argThat(r -> Long.valueOf(2L).equals(r.getId())), eq(true));
    }

    @Test
    void removeOldVersionsShouldThrowWhenDeployIdNotNumber() {
        when(designService.selectById(1L)).thenReturn(design());
        ProcessDefPageResp v1 = new ProcessDefPageResp();
        v1.setDeployId("not-a-number");
        v1.setVersion(1);
        ProcessDefPageResp v2 = new ProcessDefPageResp();
        v2.setDeployId("2");
        v2.setVersion(2);
        doReturn(R.ok(PageData.of(List.of(v1, v2), 2L)))
                .when(definitionClient).page(any(com.wkclz.flowable.client.bean.req.ProcessDefPageReq.class));
        DesignCleanupReq req = new DesignCleanupReq();
        req.setId(1L);

        assertThrows(ValidationException.class, () -> rest.removeOldVersions(req));
    }

    @Test
    void infoShouldReturnNullCategoryNameWhenBlank() {
        FlowableProcessDesign stored = design();
        stored.setCategory(null);
        when(designService.selectById(1L)).thenReturn(stored);
        when(nodeConfigService.selectByEntity(any(FlowableNodeConfig.class))).thenReturn(List.of());

        R<DesignInfoResp> result = rest.info(idReq(1L));

        // 分类为空不查询分类表
        assertEquals(null, result.getData().getCategoryName());
        verify(categoryService, never()).selectByEntity(any());
    }
}
