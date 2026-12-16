package com.wkclz.micro.dag.handler.demo;

import com.wkclz.micro.dag.bean.enums.NodeCategory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * demo handler 装配配置单测：@Bean 方法逐个实例化，验证注册清单与条件装配类
 */
class DagDemoHandlerConfigTest {

    @Test
    void beanMethods_createHandlers() {
        DagDemoHandlerConfig config = new DagDemoHandlerConfig();

        assertEquals("demo-log-print", config.logPrintHandler().nodeCode());
        assertEquals("demo-delay", config.delayHandler().nodeCode());
        assertEquals("demo-transform", config.transformHandler().nodeCode());
        assertEquals("demo-http-call", config.httpCallHandler().nodeCode());
        assertEquals("demo-fail", config.demoFailHandler().nodeCode());
    }

    @Test
    void scriptHandlerConfig_createsScriptExecHandler() {
        // GraalJS 在 test classpath 存在，条件装配命中
        DagDemoHandlerConfig.ScriptHandlerConfig config = new DagDemoHandlerConfig.ScriptHandlerConfig();

        ScriptExecHandler handler = config.scriptExecHandler();

        assertEquals("demo-script-exec", handler.nodeCode());
        assertEquals(NodeCategory.DEMO.name(), handler.category());
    }
}
