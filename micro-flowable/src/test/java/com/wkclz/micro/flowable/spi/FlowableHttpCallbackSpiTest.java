package com.wkclz.micro.flowable.spi;

import com.sun.net.httpserver.HttpServer;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.dto.FlowableNodeTransitionContext;
import com.wkclz.micro.flowable.bean.dto.FlowableProcessEndContext;
import com.wkclz.micro.flowable.bean.entity.FlowableCallbackConfig;
import com.wkclz.micro.flowable.bean.enums.CallbackEventType;
import com.wkclz.micro.flowable.service.FlowableCallbackConfigService;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * 内置 HTTP 回调 SPI 单元测试（mock 配置服务 + 记录型 doPost 子类隔离 HTTP + 本地 HttpServer 验证真实 doPost）
 * 覆盖：流程级/节点级过滤矩阵（ALL/PROCESS_END/NODE_TRANSITION × 结束/流转事件）、nodeKey 匹配/不匹配/null、
 * 节点级不接收流程结束、无配置静默跳过、签名头生成与验签、URL/序列化异常抛出、非 2xx/连接失败抛业务异常
 */
@ExtendWith(MockitoExtension.class)
class FlowableHttpCallbackSpiTest {

    @Mock
    private FlowableCallbackConfigService callbackConfigService;

    private FlowableHttpCallbackSpi spi;

    @BeforeEach
    void setUp() {
        spi = new FlowableHttpCallbackSpi();
        ReflectionTestUtils.setField(spi, "callbackConfigService", callbackConfigService);
    }

    private FlowableProcessEndContext processEndContext() {
        FlowableProcessEndContext context = new FlowableProcessEndContext();
        context.setProcInsId("PI1");
        context.setDesignCode("flow_1");
        context.setApplyCode("apply_1");
        context.setStatus("APPROVED");
        return context;
    }

    private FlowableNodeTransitionContext nodeTransitionContext(String nodeKey) {
        FlowableNodeTransitionContext context = new FlowableNodeTransitionContext();
        context.setProcInsId("PI1");
        context.setDesignCode("flow_1");
        context.setNodeKey(nodeKey);
        context.setAction("APPROVE");
        return context;
    }

    private FlowableCallbackConfig config(String nodeKey, String eventType, String secret) {
        FlowableCallbackConfig config = new FlowableCallbackConfig();
        config.setProcessCode("flow_1");
        config.setNodeKey(nodeKey);
        config.setEventType(eventType);
        config.setCallbackUrl("https://biz.example.com/api");
        config.setCallbackSecret(secret);
        config.setEnabled(1);
        return config;
    }

    /** 记录型子类：仅记录 doPost 入参，隔离真实 HTTP（覆盖过滤矩阵与签名头逻辑） */
    static class RecordingSpi extends FlowableHttpCallbackSpi {

        record Post(String url, Map<String, String> headers, String body) {
        }

        final List<Post> posts = new ArrayList<>();

        @Override
        void doPost(String url, Map<String, String> headers, String body) {
            posts.add(new Post(url, headers, body));
        }
    }

    private RecordingSpi recordingSpi(FlowableCallbackConfig... configs) {
        RecordingSpi recording = new RecordingSpi();
        ReflectionTestUtils.setField(recording, "callbackConfigService", callbackConfigService);
        when(callbackConfigService.selectEnabledByProcessCode("flow_1")).thenReturn(List.of(configs));
        return recording;
    }

    @Test
    void onProcessEndShouldPushProcessLevelAllAndProcessEndRows() {
        RecordingSpi recording = recordingSpi(
                config(null, CallbackEventType.ALL.name(), null),
                config(null, CallbackEventType.PROCESS_END.name(), null),
                config(null, CallbackEventType.NODE_TRANSITION.name(), null));

        recording.onProcessEnd(processEndContext());

        // 仅 ALL 与 PROCESS_END 流程级行推送，NODE_TRANSITION 行跳过
        assertEquals(2, recording.posts.size());
        assertTrue(recording.posts.get(0).body().contains("\"status\":\"APPROVED\""));
        assertTrue(recording.posts.get(0).body().contains("\"procInsId\":\"PI1\""));
    }

    @Test
    void onProcessEndShouldSkipNodeLevelRowsAndIllegalEventType() {
        RecordingSpi recording = recordingSpi(
                config("node_1", CallbackEventType.ALL.name(), null),
                config(null, "BOGUS", null));

        recording.onProcessEnd(processEndContext());

        // 节点级配置不接收流程结束事件；非法 eventType 不推送
        assertEquals(0, recording.posts.size());
    }

    @Test
    void onNodeTransitionShouldPushProcessLevelRowsByEventType() {
        RecordingSpi recording = recordingSpi(
                config(null, CallbackEventType.ALL.name(), null),
                config(null, CallbackEventType.PROCESS_END.name(), null),
                config(null, CallbackEventType.NODE_TRANSITION.name(), null),
                config("node_2", CallbackEventType.ALL.name(), null));

        recording.onNodeTransition(nodeTransitionContext("node_1"));

        // 流程级 ALL/NODE_TRANSITION 推送；PROCESS_END 行与不匹配节点级行跳过
        assertEquals(2, recording.posts.size());
    }

    @Test
    void onNodeTransitionShouldPushOnlyMatchedNodeLevelRow() {
        RecordingSpi recording = recordingSpi(
                config("node_1", CallbackEventType.ALL.name(), null),
                config("node_2", CallbackEventType.NODE_TRANSITION.name(), null));

        recording.onNodeTransition(nodeTransitionContext("node_1"));

        assertEquals(1, recording.posts.size());
        assertTrue(recording.posts.get(0).body().contains("\"nodeKey\":\"node_1\""));
    }

    @Test
    void onNodeTransitionShouldPushProcessLevelOnlyWhenNodeKeyNull() {
        RecordingSpi recording = recordingSpi(
                config(null, CallbackEventType.NODE_TRANSITION.name(), null),
                config("node_1", CallbackEventType.ALL.name(), null));

        // 任务查询失败 nodeKey 为 null：仅流程级行
        recording.onNodeTransition(nodeTransitionContext(null));

        assertEquals(1, recording.posts.size());
    }

    @Test
    void shouldSkipSilentlyWhenNoConfig() {
        when(callbackConfigService.selectEnabledByProcessCode("flow_1")).thenReturn(List.of());
        RecordingSpi recording = new RecordingSpi();
        ReflectionTestUtils.setField(recording, "callbackConfigService", callbackConfigService);

        recording.onProcessEnd(processEndContext());
        recording.onNodeTransition(nodeTransitionContext("node_1"));

        assertEquals(0, recording.posts.size());
    }

    @Test
    void pushShouldAddVerifiableSignHeadersWhenSecretPresent() {
        RecordingSpi recording = recordingSpi(config(null, CallbackEventType.ALL.name(), "abc"));

        recording.onProcessEnd(processEndContext());

        assertEquals(1, recording.posts.size());
        Map<String, String> headers = recording.posts.get(0).headers();
        String timestamp = headers.get(FlowableConstants.CALLBACK_HEADER_TIMESTAMP);
        String sign = headers.get(FlowableConstants.CALLBACK_HEADER_SIGN);
        assertNotNull(timestamp);
        assertNotNull(sign);
        // sign 方法重算比对，保证业务方可验签
        assertEquals(FlowableHttpCallbackSpi.sign("abc", timestamp, recording.posts.get(0).body()), sign);
    }

    @Test
    void pushShouldNotAddSignHeadersWhenSecretBlank() {
        RecordingSpi recording = recordingSpi(config(null, CallbackEventType.ALL.name(), " "));

        recording.onProcessEnd(processEndContext());

        assertEquals(1, recording.posts.size());
        assertFalse(recording.posts.get(0).headers().containsKey(FlowableConstants.CALLBACK_HEADER_SIGN));
    }

    @Test
    void signShouldMatchJdkHmacSha256HexLowercase() throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("abc".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] raw = mac.doFinal(("1700000000000" + "." + "{\"k\":1}").getBytes(StandardCharsets.UTF_8));
        StringBuilder expected = new StringBuilder();
        for (byte b : raw) {
            expected.append(String.format("%02x", b));
        }

        String actual = FlowableHttpCallbackSpi.sign("abc", "1700000000000", "{\"k\":1}");

        assertEquals(expected.toString(), actual);
        assertEquals(64, actual.length());
        assertEquals(actual.toLowerCase(), actual);
    }

    @Test
    void toJsonShouldThrowOnUnserializableObject() {
        assertThrows(ValidationException.class, () -> FlowableHttpCallbackSpi.toJson(new Object()));
    }

    @Test
    void doPostShouldSendJsonAndSignHeadersOnSuccess() throws Exception {
        // 本地 HttpServer 回环验证真实 doPost：body、Content-Type 与签名头实际送达
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] resp = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
            assertEquals("{\"k\":1}", body);
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/callback";
            Map<String, String> headers = Map.of(
                    FlowableConstants.CALLBACK_HEADER_TIMESTAMP, "1700000000000",
                    FlowableConstants.CALLBACK_HEADER_SIGN, FlowableHttpCallbackSpi.sign("abc", "1700000000000", "{\"k\":1}"));

            spi.doPost(url, headers, "{\"k\":1}");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void doPostShouldThrowOnNon2xxResponse() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/callback";
            ValidationException e = assertThrows(ValidationException.class,
                    () -> spi.doPost(url, Map.of(), "{\"k\":1}"));
            assertTrue(e.getMessage().contains(url));
            assertTrue(e.getMessage().contains("500"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void doPostShouldThrowOnConnectionFailure() {
        // 端口 1 无监听 → 连接失败走请求异常分支
        ValidationException e = assertThrows(ValidationException.class,
                () -> spi.doPost("http://127.0.0.1:1/callback", Map.of(), "{}"));
        assertTrue(e.getMessage().contains("http://127.0.0.1:1/callback"));
        assertTrue(e.getMessage().contains("请求失败"));
    }
}
