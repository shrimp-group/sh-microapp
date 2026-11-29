package com.wkclz.micro.liteflow.rest;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * LiteFlow 通用 REST 空控制器实例化测试（隐式默认构造器为独立覆盖行）
 */
class CommonLiteFlowRestTest {

    @Test
    void shouldInstantiate() {
        assertNotNull(new CommonLiteFlowRest());
    }

}
