package com.wkclz.micro.liteflow.demo;

import com.yomahub.liteflow.core.FlowExecutor;
import com.yomahub.liteflow.flow.LiteflowResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * LiteFlow 示例组件单元测试：示例节点直接实例化执行，FlowExecutor 一律 mock，不真实执行链路
 */
@ExtendWith(MockitoExtension.class)
class LiteFlowDemoTest {

    @Mock
    private FlowExecutor flowExecutor;

    @Mock
    private LiteflowResponse response;

    private LiteFlowDemo demo;

    @BeforeEach
    void setUp() {
        demo = new LiteFlowDemo();
        ReflectionTestUtils.setField(demo, "flowExecutor", flowExecutor);
    }

    @Test
    void runShouldLogSuccessWhenChainSucceeds() throws Exception {
        when(response.isSuccess()).thenReturn(true);
        when(flowExecutor.execute2Resp(anyString(), any(String[].class))).thenReturn(response);

        demo.run("haha");

        verify(flowExecutor).execute2Resp(anyString(), any(String[].class));
    }

    @Test
    void runShouldLogFailureWhenChainFails() throws Exception {
        when(response.isSuccess()).thenReturn(false);
        when(flowExecutor.execute2Resp(anyString(), any(String[].class))).thenReturn(response);

        demo.run("haha");
    }

    @Test
    void demoComponentsShouldProcessWithoutError() {
        new ACmp().process();
        new BCmp().process();
        new CCmp().process();
    }

}
