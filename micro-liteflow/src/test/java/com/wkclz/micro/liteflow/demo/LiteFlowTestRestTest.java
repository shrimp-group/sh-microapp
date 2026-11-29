package com.wkclz.micro.liteflow.demo;

import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;

/**
 * LiteFlow 测试接口单元测试：mock LiteFlowDemo，覆盖成功与异常分支
 */
@ExtendWith(MockitoExtension.class)
class LiteFlowTestRestTest {

    @Mock
    private LiteFlowDemo liteFlowDemo;

    @InjectMocks
    private LiteFlowTestRest rest;

    @Test
    void liteflowTestShouldReturnOkWhenRunSucceeds() {
        R<String> result = rest.liteflowTest();

        assertEquals("liteflow test", result.getData());
    }

    @Test
    void liteflowTestShouldThrowValidationExceptionWhenRunFails() throws Exception {
        doThrow(new RuntimeException("boom")).when(liteFlowDemo).run("haha");

        ValidationException ex = assertThrows(ValidationException.class, () -> rest.liteflowTest());

        assertEquals("LiteFlow 测试执行失败: boom", ex.getMessage());
    }

}
