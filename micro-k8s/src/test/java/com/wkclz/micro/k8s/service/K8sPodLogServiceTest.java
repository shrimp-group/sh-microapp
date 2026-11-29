package com.wkclz.micro.k8s.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.k8s.bean.req.K8sPodLogReq;
import com.wkclz.micro.k8s.helper.KubeConfigHelper;
import io.kubernetes.client.PodLogs;
import io.kubernetes.client.openapi.ApiClient;
import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.models.V1Container;
import io.kubernetes.client.openapi.models.V1Pod;
import io.kubernetes.client.openapi.models.V1PodSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pod 滚动日志服务单元测试：K8s SDK（CoreV1Api/PodLogs/ApiClient）全部 mock，
 * 经 mockConstruction 拦截流式日志管道；SSE 推送、断开、异常中断分支全量覆盖。
 */
@ExtendWith(MockitoExtension.class)
class K8sPodLogServiceTest {

    @Mock
    private KubeConfigHelper kubeConfigHelper;

    @InjectMocks
    private K8sPodLogService service;

    // ---------- 工具方法 ----------

    private K8sPodLogReq req(String containerName) {
        K8sPodLogReq req = new K8sPodLogReq();
        req.setClusterName("c1");
        req.setNamespace("ns1");
        req.setName("p1");
        req.setContainerName(containerName);
        req.setTailLines(100);
        req.setSinceSeconds(60);
        req.setTimestamps(Boolean.FALSE);
        return req;
    }

    private SseEmitter emitter() {
        return mock(SseEmitter.class);
    }

    private void invokeStreamLog(K8sPodLogReq req, SseEmitter emitter, AtomicReference<InputStream> streamRef)
            throws Exception {
        Method method = K8sPodLogService.class.getDeclaredMethod("streamLog",
                K8sPodLogReq.class, SseEmitter.class, AtomicReference.class);
        method.setAccessible(true);
        method.invoke(service, req, emitter, streamRef);
    }

    private V1Pod podWithContainers(String... containerNames) {
        V1PodSpec spec = new V1PodSpec();
        spec.setContainers(java.util.Arrays.stream(containerNames)
                .map(name -> new V1Container().name(name)).toList());
        return new V1Pod().spec(spec);
    }

    private static class CloseFailingStream extends InputStream {
        @Override
        public int read() {
            return -1;
        }

        @Override
        public void close() throws IOException {
            throw new IOException("close failed");
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T readField(Object target, String name) throws Exception {
        Field field = findField(target.getClass(), name);
        field.setAccessible(true);
        return (T) field.get(target);
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // 继续向父类查找
            }
        }
        throw new NoSuchFieldException(name);
    }

    // ---------- stream() 入口与回调 ----------

    @Test
    void streamShouldRegisterCallbacksAndFailFastWhenApiClientError() throws Exception {
        when(kubeConfigHelper.getStreamLogApiClient(anyString()))
                .thenThrow(new ValidationException("集群不存在"));

        SseEmitter emitter = service.stream(req(null));
        assertNotNull(emitter);

        // 等待异步任务结束（getStreamLogApiClient 立即抛异常，任务快速完成）
        Thread.sleep(500);

        // 触发 stream() 注册的三个回调 lambda，覆盖 closeStream 分支
        Runnable completionCallback = readField(emitter, "completionCallback");
        assertNotNull(completionCallback);
        completionCallback.run();

        Runnable timeoutCallback = readField(emitter, "timeoutCallback");
        assertNotNull(timeoutCallback);
        timeoutCallback.run();

        Consumer<Throwable> errorCallback = readField(emitter, "errorCallback");
        assertNotNull(errorCallback);
        errorCallback.accept(new RuntimeException("net broken"));
    }

    // ---------- streamLog 主流程（反射直调，mock SDK 构造） ----------

    @Test
    void streamLogShouldAutoDetectContainerAndPushLines() throws Exception {
        SseEmitter emitter = emitter();
        AtomicReference<InputStream> streamRef = new AtomicReference<>();
        String content = String.join("\n", java.util.stream.IntStream.rangeClosed(1, 10)
                .mapToObj(i -> "line-" + i).toList()) + "\n";
        V1Pod pod = podWithContainers("app", "sidecar");

        try (MockedConstruction<PodLogs> ignoredPodLogs = mockConstructionWithStream(new ByteArrayInputStream(
                content.getBytes(StandardCharsets.UTF_8)));
             MockedConstruction<CoreV1Api> ignoredCoreApi = mockConstruction(CoreV1Api.class, (mock, context) -> {
                 CoreV1Api.APIreadNamespacedPodRequest request = mock(CoreV1Api.APIreadNamespacedPodRequest.class);
                 when(mock.readNamespacedPod(anyString(), anyString())).thenReturn(request);
                 when(request.execute()).thenReturn(pod);
             })) {
            when(kubeConfigHelper.getStreamLogApiClient("c1")).thenReturn(mock(ApiClient.class));
            invokeStreamLog(req(null), emitter, streamRef);
        }

        verify(emitter, org.mockito.Mockito.times(10)).send(contains("line-"));
        verify(emitter).complete();
    }

    private MockedConstruction<PodLogs> mockConstructionWithStream(InputStream stream) {
        return mockConstruction(PodLogs.class, (mock, context) -> when(mock.streamNamespacedPodLog(
                anyString(), anyString(), anyString(), any(), any(), anyBoolean())).thenReturn(stream));
    }

    @Test
    void streamLogShouldThrowWhenPodHasNoContainer() throws Exception {
        SseEmitter emitter = emitter();
        AtomicReference<InputStream> streamRef = new AtomicReference<>();

        try (MockedConstruction<CoreV1Api> ignored = mockConstruction(CoreV1Api.class, (mock, context) -> {
            CoreV1Api.APIreadNamespacedPodRequest request = mock(CoreV1Api.APIreadNamespacedPodRequest.class);
            when(mock.readNamespacedPod(anyString(), anyString())).thenReturn(request);
            when(request.execute()).thenReturn(podWithContainers());
        })) {
            when(kubeConfigHelper.getStreamLogApiClient("c1")).thenReturn(mock(ApiClient.class));
            invokeStreamLog(req(" "), emitter, streamRef);
        }

        assertNull(streamRef.get());
        verify(emitter).complete();
    }

    @Test
    void streamLogShouldSendErrorOnApiException() throws Exception {
        SseEmitter emitter = emitter();
        AtomicReference<InputStream> streamRef = new AtomicReference<>();

        try (MockedConstruction<PodLogs> ignored = mockConstruction(PodLogs.class, (mock, context) ->
                when(mock.streamNamespacedPodLog(anyString(), anyString(), anyString(), any(), any(), anyBoolean()))
                        .thenThrow(new ApiException(500, "k8s down")))) {
            when(kubeConfigHelper.getStreamLogApiClient("c1")).thenReturn(mock(ApiClient.class));
            invokeStreamLog(req("app"), emitter, streamRef);
        }

        verify(emitter).send(any(SseEmitter.SseEventBuilder.class));
        verify(emitter).complete();
    }

    @Test
    void streamLogShouldSendErrorOnUnexpectedException() throws Exception {
        SseEmitter emitter = emitter();
        AtomicReference<InputStream> streamRef = new AtomicReference<>();

        try (MockedConstruction<PodLogs> ignored = mockConstruction(PodLogs.class, (mock, context) ->
                when(mock.streamNamespacedPodLog(anyString(), anyString(), anyString(), any(), any(), anyBoolean()))
                        .thenThrow(new RuntimeException("unexpected")))) {
            when(kubeConfigHelper.getStreamLogApiClient("c1")).thenReturn(mock(ApiClient.class));
            invokeStreamLog(req("app"), emitter, streamRef);
        }

        verify(emitter).send(any(SseEmitter.SseEventBuilder.class));
        verify(emitter).complete();
    }

    @Test
    void streamLogShouldBreakWhenSseDisconnected() throws Exception {
        SseEmitter emitter = emitter();
        AtomicReference<InputStream> streamRef = new AtomicReference<>();
        doThrow(new IOException("broken pipe")).when(emitter).send(anyString());
        when(kubeConfigHelper.getStreamLogApiClient("c1")).thenReturn(mock(ApiClient.class));

        try (MockedConstruction<PodLogs> ignored = mockConstructionWithStream(new ByteArrayInputStream(
                "line-1\nline-2\n".getBytes(StandardCharsets.UTF_8)))) {
            invokeStreamLog(req("app"), emitter, streamRef);
        }

        // 断开后不再继续推送，且 finally 关闭流并 complete
        verify(emitter).send("line-1");
        verify(emitter).complete();
    }

    @Test
    void streamLogShouldSendInfoWhenNoLogOutput() throws Exception {
        SseEmitter emitter = emitter();
        AtomicReference<InputStream> streamRef = new AtomicReference<>();
        when(kubeConfigHelper.getStreamLogApiClient("c1")).thenReturn(mock(ApiClient.class));

        try (MockedConstruction<PodLogs> ignored = mockConstructionWithStream(
                new ByteArrayInputStream(new byte[0]))) {
            invokeStreamLog(req("app"), emitter, streamRef);
        }

        ArgumentCaptor<SseEmitter.SseEventBuilder> captor =
                ArgumentCaptor.forClass(SseEmitter.SseEventBuilder.class);
        verify(emitter).send(captor.capture());
        assertNotNull(captor.getValue());
        verify(emitter).complete();
    }

    @Test
    void streamLogShouldCloseFailingStreamQuietly() throws Exception {
        SseEmitter emitter = emitter();
        AtomicReference<InputStream> streamRef = new AtomicReference<>();
        when(kubeConfigHelper.getStreamLogApiClient("c1")).thenReturn(mock(ApiClient.class));

        try (MockedConstruction<PodLogs> ignored = mockConstructionWithStream(new CloseFailingStream())) {
            invokeStreamLog(req("app"), emitter, streamRef);
        }

        // finally 中 closeStream 吞掉 close 异常后 emitter.complete 正常执行
        assertDoesNotThrow(() -> verify(emitter).complete());
    }

    @Test
    void streamLogShouldLogWhenCompleteThrows() throws Exception {
        SseEmitter emitter = emitter();
        AtomicReference<InputStream> streamRef = new AtomicReference<>();
        doThrow(new IllegalStateException("already completed")).when(emitter).complete();
        when(kubeConfigHelper.getStreamLogApiClient("c1")).thenReturn(mock(ApiClient.class));

        try (MockedConstruction<PodLogs> ignored = mockConstructionWithStream(
                new ByteArrayInputStream(new byte[0]))) {
            invokeStreamLog(req("app"), emitter, streamRef);
        }
        // complete 抛异常被吞掉，不向外传播
    }

    @Test
    void streamLogShouldLogWhenErrorEventSendFails() throws Exception {
        SseEmitter emitter = emitter();
        AtomicReference<InputStream> streamRef = new AtomicReference<>();
        doThrow(new IllegalStateException("not initialized"))
                .when(emitter).send(any(SseEmitter.SseEventBuilder.class));
        when(kubeConfigHelper.getStreamLogApiClient("c1")).thenReturn(mock(ApiClient.class));

        try (MockedConstruction<PodLogs> ignored = mockConstruction(PodLogs.class, (mock, context) ->
                when(mock.streamNamespacedPodLog(anyString(), anyString(), anyString(), any(), any(), anyBoolean()))
                        .thenThrow(new ApiException(500, "k8s down")))) {
            invokeStreamLog(req("app"), emitter, streamRef);
        }
        // sendError 内部吞掉发送异常
    }

    @Test
    void streamLogShouldLogWhenInfoEventSendFails() throws Exception {
        SseEmitter emitter = emitter();
        AtomicReference<InputStream> streamRef = new AtomicReference<>();
        doThrow(new IllegalStateException("not initialized"))
                .when(emitter).send(any(SseEmitter.SseEventBuilder.class));
        when(kubeConfigHelper.getStreamLogApiClient("c1")).thenReturn(mock(ApiClient.class));

        try (MockedConstruction<PodLogs> ignored = mockConstructionWithStream(
                new ByteArrayInputStream(new byte[0]))) {
            invokeStreamLog(req("app"), emitter, streamRef);
        }
        // sendInfo 内部吞掉发送异常
    }
}
