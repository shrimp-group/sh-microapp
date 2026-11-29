package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.flowable.client.bean.resp.ProcessDefListResp;
import com.wkclz.flowable.client.bean.resp.ProcessDefPageResp;
import com.wkclz.flowable.client.bean.resp.ProcessDefResp;
import com.wkclz.flowable.client.bean.resp.ProcessDeployPageResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.flowable.client.flowable.ProcessDefinitionClient;
import com.wkclz.flowable.client.flowable.ProcessDeployClient;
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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;

/**
 * 透传查询 REST 单元测试（mock Client，验证纯转发与级联开关语义）
 * 覆盖：流程定义分页/详情/列表、部署记录分页/删除（固定 cascade=false）
 */
@ExtendWith(MockitoExtension.class)
class DefinitionPassthroughRestTest {

    @Mock
    private ProcessDeployClient deployClient;
    @Mock
    private ProcessDefinitionClient definitionClient;

    @InjectMocks
    private DefinitionPassthroughRest rest;

    @BeforeEach
    void setUp() {
        FlowableClient client = new FlowableClient(deployClient, definitionClient, null, null, null);
        ReflectionTestUtils.setField(rest, "flowableClient", client);
    }

    @Test
    void definitionPageShouldPassThrough() {
        R<PageData<ProcessDefPageResp>> expected = R.ok(PageData.of(List.of(), 0L));
        doReturn(expected).when(definitionClient).page(any(com.wkclz.flowable.client.bean.req.ProcessDefPageReq.class));

        assertSame(expected, rest.definitionPage(new com.wkclz.flowable.client.bean.req.ProcessDefPageReq()));
    }

    @Test
    void definitionInfoShouldPassThrough() {
        R<ProcessDefResp> expected = R.ok(new ProcessDefResp());
        doReturn(expected).when(definitionClient).info("PD1");

        assertSame(expected, rest.definitionInfo("PD1"));
    }

    @Test
    void definitionListShouldPassThrough() {
        R<List<ProcessDefListResp>> expected = R.ok(List.of());
        doReturn(expected).when(definitionClient).list();

        assertSame(expected, rest.definitionList());
    }

    @Test
    void deployPageShouldPassThrough() {
        R<PageData<ProcessDeployPageResp>> expected = R.ok(PageData.of(List.of(), 0L));
        doReturn(expected).when(deployClient).page(any(com.wkclz.flowable.client.bean.req.ProcessDeployPageReq.class));

        assertSame(expected, rest.deployPage(new com.wkclz.flowable.client.bean.req.ProcessDeployPageReq()));
    }

    @Test
    void deployRemoveShouldKeepCascadeFalse() {
        RemoveReq req = new RemoveReq();
        req.setId(9L);
        doReturn(R.ok(1)).when(deployClient).remove(any(RemoveReq.class), eq(false));

        assertEquals(1, rest.deployRemove(req).getData());
        // 透传语义固定保留历史（cascade=false）
        verify(deployClient).remove(any(RemoveReq.class), eq(false));
    }
}
