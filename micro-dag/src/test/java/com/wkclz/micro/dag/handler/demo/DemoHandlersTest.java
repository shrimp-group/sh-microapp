package com.wkclz.micro.dag.handler.demo;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.dag.api.NodeContext;
import com.wkclz.micro.dag.api.NodeResult;
import com.wkclz.micro.dag.bean.enums.NodeCategory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * demo handler 单元测试
 */
class DemoHandlersTest {

    private NodeContext ctx(String inputJson, AtomicBoolean interrupted) {
        return new NodeContext("INS-1", "node-1", "TRC-1", 1, inputJson, interrupted == null ? () -> false : interrupted::get);
    }

    // ---------- category ----------

    @Test
    void demoHandlersCategoryIsDemo() {
        assertEquals(NodeCategory.DEMO.name(), new LogPrintHandler().category());
        assertEquals(NodeCategory.DEMO.name(), new DelayHandler().category());
        assertEquals(NodeCategory.DEMO.name(), new TransformHandler().category());
        assertEquals(NodeCategory.DEMO.name(), new HttpCallHandler().category());
        assertEquals(NodeCategory.DEMO.name(), new ScriptExecHandler().category());
    }

    // ---------- demo-log-print ----------

    @Test
    void logPrintEchoesParams() {
        LogPrintHandler handler = new LogPrintHandler();
        assertEquals("demo-log-print", handler.nodeCode());
        NodeResult result = handler.execute(ctx("{\"msg\":\"hello\"}", null));
        assertEquals(Map.of("echo", Map.of("msg", "hello")), result.getOutput());
    }

    @Test
    void logPrintBlankParamsReturnsEmptyEcho() {
        LogPrintHandler handler = new LogPrintHandler();
        NodeResult result = handler.execute(ctx(null, null));
        assertEquals(Map.of("echo", Map.of()), result.getOutput());
    }

    // ---------- demo-delay ----------

    @Test
    void delaySleepsConfiguredMs() throws Exception {
        DelayHandler handler = new DelayHandler();
        NodeResult result = handler.execute(ctx("{\"ms\":250}", null));
        assertNotNull(result.getOutput());
        assertTrue((Long) result.getOutput().get("sleptMs") >= 250);
    }

    @Test
    void delayDefaultsTo1000MsCap300000() {
        DelayHandler handler = new DelayHandler();
        assertEquals(1000L, handler.resolveMs(ctx(null, null)));
        assertEquals(300000L, handler.resolveMs(ctx("{\"ms\":999999}", null)));
        assertThrows(ValidationException.class, () -> handler.resolveMs(ctx("{\"ms\":\"abc\"}", null)));
    }

    @Test
    void delayCooperativeInterrupt() throws Exception {
        DelayHandler handler = new DelayHandler();
        AtomicBoolean flag = new AtomicBoolean(true);
        assertThrows(InterruptedException.class, () -> handler.execute(ctx("{\"ms\":1000}", flag)));
    }

    // ---------- demo-transform ----------

    @Test
    void transformMergesParamsAndProcessedAt() {
        TransformHandler handler = new TransformHandler();
        NodeResult result = handler.execute(ctx("{\"a\":1,\"b\":\"x\"}", null));
        Map<String, Object> output = result.getOutput();
        assertEquals(1, output.get("a"));
        assertEquals("x", output.get("b"));
        assertNotNull(output.get("processedAt"));
    }

    // ---------- demo-http-call ----------

    @Test
    void httpMissingUrlRejected() {
        HttpCallHandler handler = new HttpCallHandler();
        assertThrows(ValidationException.class, () -> handler.execute(ctx(null, null)));
    }

    @Test
    void httpUnsupportedMethodRejected() {
        HttpCallHandler handler = new HttpCallHandler();
        assertThrows(ValidationException.class, () -> handler.execute(ctx("{\"url\":\"http://localhost:1/x\",\"method\":\"BREW\"}", null)));
    }

    // ---------- demo-script-exec ----------

    @Test
    void scriptExecutesHandleFunction() {
        ScriptExecHandler handler = new ScriptExecHandler();
        String script = "function handle(input) { return { upper: input.msg.toUpperCase(), n: input.n * 2 }; }";
        NodeResult result = handler.execute(ctx("{\"script\":\"" + script.replace("\"", "\\\"") + "\",\"msg\":\"hi\",\"n\":21}", null));
        assertEquals("HI", result.getOutput().get("upper"));
        assertEquals(42, result.getOutput().get("n"));
    }

    @Test
    void scriptScalarResultWrapped() {
        ScriptExecHandler handler = new ScriptExecHandler();
        String script = "function handle(input) { return 7; }";
        NodeResult result = handler.execute(ctx("{\"script\":\"" + script + "\"}", null));
        assertEquals(Map.of("result", 7), result.getOutput());
    }

    @Test
    void scriptMissingOrNoHandleRejected() {
        ScriptExecHandler handler = new ScriptExecHandler();
        assertThrows(ValidationException.class, () -> handler.execute(ctx(null, null)));
        assertThrows(ValidationException.class, () -> handler.execute(ctx("{\"script\":\"var x = 1;\"}", null)));
    }

    @Test
    void scriptRuntimeError_wrappedAsValidationException() {
        // 脚本运行时异常：包装为校验异常外抛
        ScriptExecHandler handler = new ScriptExecHandler();
        String script = "function handle(input) { throw new Error('boom'); }";
        ValidationException e = assertThrows(ValidationException.class,
            () -> handler.execute(ctx("{\"script\":\"" + script + "\"}", null)));
        assertTrue(e.getMessage().contains("脚本执行失败"));
    }

    @Test
    void scriptNonSerializableResult_rejected() {
        // handle 返回 undefined（JSON.stringify 结果非字符串）：拒绝不可序列化返回值
        ScriptExecHandler handler = new ScriptExecHandler();
        String script = "function handle(input) { return undefined; }";
        ValidationException e = assertThrows(ValidationException.class,
            () -> handler.execute(ctx("{\"script\":\"" + script + "\"}", null)));
        assertTrue(e.getMessage().contains("不可序列化"));
    }

    // ---------- nodeCode / nodeName / paramSchema ----------

    @Test
    void handlerCodesAndNames() {
        assertEquals("demo-log-print", new LogPrintHandler().nodeCode());
        assertEquals("演示-日志打印", new LogPrintHandler().nodeName());
        assertEquals("demo-delay", new DelayHandler().nodeCode());
        assertEquals("演示-延时", new DelayHandler().nodeName());
        assertEquals("demo-transform", new TransformHandler().nodeCode());
        assertEquals("演示-数据转换", new TransformHandler().nodeName());
        assertEquals("demo-http-call", new HttpCallHandler().nodeCode());
        assertEquals("演示-HTTP调用", new HttpCallHandler().nodeName());
        assertEquals("demo-script-exec", new ScriptExecHandler().nodeCode());
        assertEquals("演示-JS脚本", new ScriptExecHandler().nodeName());
        assertEquals("demo-fail", new DemoFailHandler().nodeCode());
        assertEquals("演示-可控失败", new DemoFailHandler().nodeName());
    }

    @Test
    void demoFailHandler_paramSchemaDeclared() {
        List<com.wkclz.micro.dag.bean.dto.NodeParamDef> schema = new DemoFailHandler().paramSchema();
        assertEquals(2, schema.size());
        assertEquals("failTimes", schema.get(0).getKey());
        assertEquals("0", schema.get(0).getDefaultValue());
        assertEquals("msg", schema.get(1).getKey());
        assertEquals("simulated failure", schema.get(1).getDefaultValue());
    }

    // ---------- demo-http-call 真实往返（JDK 内嵌 HttpServer） ----------

    @Test
    void httpCall_getAndPost_realRoundTrip() throws Exception {
        com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(
            new java.net.InetSocketAddress(0), 0);
        server.createContext("/hello", exchange -> {
            byte[] resp = "hello-dag".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, resp.length);
            try (var out = exchange.getResponseBody()) {
                out.write(resp);
            }
        });
        server.start();
        try {
            HttpCallHandler handler = new HttpCallHandler();
            String url = "http://localhost:" + server.getAddress().getPort() + "/hello";
            // GET + 自定义 headers
            NodeResult get = handler.execute(ctx("{\"url\":\"" + url
                + "\",\"headers\":{\"X-Test\":\"1\"}}", null));
            assertEquals(200, get.getOutput().get("status"));
            assertEquals("hello-dag", get.getOutput().get("body"));
            // POST + body
            NodeResult post = handler.execute(ctx("{\"url\":\"" + url
                + "\",\"method\":\"post\",\"body\":{\"k\":1}}", null));
            assertEquals(200, post.getOutput().get("status"));
            // method 大小写归一 + ctx 过程日志
            assertEquals(200, handler.execute(ctx("{\"url\":\"" + url + "\",\"method\":\" delete \"}", null))
                .getOutput().get("status"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void httpCall_overlongBody_truncated() throws Exception {
        com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(
            new java.net.InetSocketAddress(0), 0);
        server.createContext("/big", exchange -> {
            byte[] resp = new byte[3000];
            java.util.Arrays.fill(resp, (byte) 'x');
            exchange.sendResponseHeaders(200, resp.length);
            try (var out = exchange.getResponseBody()) {
                out.write(resp);
            }
        });
        server.start();
        try {
            HttpCallHandler handler = new HttpCallHandler();
            String url = "http://localhost:" + server.getAddress().getPort() + "/big";
            NodeResult result = handler.execute(ctx("{\"url\":\"" + url + "\"}", null));
            assertEquals(2000, String.valueOf(result.getOutput().get("body")).length());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void truncate_nullBody_returnsEmpty() {
        HttpCallHandler handler = new HttpCallHandler();
        assertEquals("", org.springframework.test.util.ReflectionTestUtils.invokeMethod(
            handler, "truncate", new Object[]{null}));
    }
}
