package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.entity.FlowableProcessVersion;
import com.wkclz.micro.flowable.bean.req.NodeListReq;
import com.wkclz.micro.flowable.bean.req.NodeUpdateReq;
import com.wkclz.micro.flowable.bean.resp.NodeConfigResp;
import com.wkclz.micro.flowable.service.FlowableNodeConfigService;
import com.wkclz.micro.flowable.service.FlowableProcessVersionService;
import com.wkclz.web.bean.IdReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 节点配置 REST 单元测试（mock Service）
 * 覆盖：列表（显式版本/缺省草稿优先/缺省最新已发布/无版本空列表）、详情（缺失抛错）、
 * 修改（缺失抛错/乐观锁冲突抛错/字段非空才更新）
 */
@ExtendWith(MockitoExtension.class)
class NodeConfigRestTest {

    @Mock
    private FlowableNodeConfigService nodeConfigService;
    @Mock
    private FlowableProcessVersionService versionService;

    @InjectMocks
    private NodeConfigRest rest;

    private IdReq idReq(Long id) {
        IdReq req = new IdReq();
        req.setId(id);
        return req;
    }

    private FlowableProcessVersion version(int no, String status) {
        FlowableProcessVersion v = new FlowableProcessVersion();
        v.setProcessCode("flow_1");
        v.setProcessVersion(no);
        v.setStatus(status);
        return v;
    }

    @Test
    void listShouldUseExplicitVersion() {
        FlowableNodeConfig node = new FlowableNodeConfig();
        node.setNodeKey("task_1");
        when(nodeConfigService.selectByProcessCodeAndVersion("flow_1", 3)).thenReturn(List.of(node));
        NodeListReq req = new NodeListReq();
        req.setProcessCode("flow_1");
        req.setProcessVersion(3);

        R<List<NodeConfigResp>> result = rest.list(req);

        assertEquals("task_1", result.getData().get(0).getNodeKey());
        // 显式版本号不查询版本行
        verify(versionService, never()).selectDraft(any());
    }

    @Test
    void listShouldPreferDraftWhenVersionMissing() {
        when(versionService.selectDraft("flow_1")).thenReturn(version(4, "DRAFT"));
        when(nodeConfigService.selectByProcessCodeAndVersion("flow_1", 4)).thenReturn(List.of());
        NodeListReq req = new NodeListReq();
        req.setProcessCode("flow_1");

        assertEquals(0, rest.list(req).getData().size());
    }

    @Test
    void listShouldFallbackToLatestPublishedWhenNoDraft() {
        when(versionService.selectDraft("flow_1")).thenReturn(null);
        when(versionService.selectLatestPublished("flow_1")).thenReturn(version(2, "DEPLOYED"));
        when(nodeConfigService.selectByProcessCodeAndVersion("flow_1", 2)).thenReturn(List.of());
        NodeListReq req = new NodeListReq();
        req.setProcessCode("flow_1");

        assertEquals(0, rest.list(req).getData().size());
    }

    @Test
    void listShouldReturnEmptyWhenNoVersion() {
        when(versionService.selectDraft("flow_1")).thenReturn(null);
        when(versionService.selectLatestPublished("flow_1")).thenReturn(null);
        NodeListReq req = new NodeListReq();
        req.setProcessCode("flow_1");

        assertEquals(0, rest.list(req).getData().size());
    }

    @Test
    void infoShouldThrowWhenMissing() {
        when(nodeConfigService.selectById(9L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> rest.info(idReq(9L)));
    }

    @Test
    void infoShouldConvertWhenFound() {
        FlowableNodeConfig node = new FlowableNodeConfig();
        node.setNodeKey("task_1");
        when(nodeConfigService.selectById(1L)).thenReturn(node);

        assertEquals("task_1", rest.info(idReq(1L)).getData().getNodeKey());
    }

    @Test
    void updateShouldThrowWhenMissing() {
        when(nodeConfigService.selectById(9L)).thenReturn(null);
        NodeUpdateReq req = new NodeUpdateReq();
        req.setId(9L);

        assertThrows(ValidationException.class, () -> rest.update(req));
    }

    @Test
    void updateShouldThrowWhenOptimisticLockConflict() {
        when(nodeConfigService.selectById(1L)).thenReturn(new FlowableNodeConfig());
        when(nodeConfigService.updateByIdSelective(any(FlowableNodeConfig.class))).thenReturn(0);
        NodeUpdateReq req = new NodeUpdateReq();
        req.setId(1L);
        req.setVersion(2);

        assertThrows(ValidationException.class, () -> rest.update(req));
    }

    @Test
    void updateShouldCopyAssigneeFields() {
        when(nodeConfigService.selectById(1L)).thenReturn(new FlowableNodeConfig());
        when(nodeConfigService.updateByIdSelective(any(FlowableNodeConfig.class))).thenReturn(1);
        NodeUpdateReq req = new NodeUpdateReq();
        req.setId(1L);
        req.setVersion(2);
        req.setAssigneeType("USER");
        req.setAssigneeValue("U5");
        req.setEmptyAssigneeStrategy("TO_ADMIN");
        req.setFormFields("{}");
        req.setApproveStrategy("COUNTERSIGN_RATIO");
        req.setApproveRatio(new java.math.BigDecimal("0.5"));

        assertEquals(1, rest.update(req).getData());
        verify(nodeConfigService).updateByIdSelective(argThat(u ->
                "USER".equals(u.getAssigneeType())
                        && "U5".equals(u.getAssigneeValue())
                        && "TO_ADMIN".equals(u.getEmptyAssigneeStrategy())
                        && "{}".equals(u.getFormFields())
                        && "COUNTERSIGN_RATIO".equals(u.getApproveStrategy())
                        && new java.math.BigDecimal("0.5").compareTo(u.getApproveRatio()) == 0
                        && Integer.valueOf(2).equals(u.getVersion())));
    }

    @Test
    void updateShouldThrowWhenApproveStrategyUnknown() {
        when(nodeConfigService.selectById(1L)).thenReturn(new FlowableNodeConfig());
        NodeUpdateReq req = new NodeUpdateReq();
        req.setId(1L);
        req.setVersion(2);
        req.setApproveStrategy("UNKNOWN");

        assertThrows(ValidationException.class, () -> rest.update(req));
        verify(nodeConfigService, never()).updateByIdSelective(any(FlowableNodeConfig.class));
    }

    @Test
    void updateShouldThrowWhenEmptyAssigneeStrategyUnknown() {
        when(nodeConfigService.selectById(1L)).thenReturn(new FlowableNodeConfig());
        NodeUpdateReq req = new NodeUpdateReq();
        req.setId(1L);
        req.setVersion(2);
        req.setEmptyAssigneeStrategy("UNKNOWN");

        assertThrows(ValidationException.class, () -> rest.update(req));
        verify(nodeConfigService, never()).updateByIdSelective(any(FlowableNodeConfig.class));
    }
}
