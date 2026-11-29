package com.wkclz.micro.flowable.aspect;

import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.flowable.client.bean.req.TaskIdReq;
import com.wkclz.flowable.client.bean.resp.TaskResp;
import com.wkclz.flowable.client.flowable.ProcessDeployClient;
import com.wkclz.flowable.client.flowable.ProcessInstanceClient;
import com.wkclz.flowable.client.flowable.TaskClient;
import com.wkclz.micro.flowable.bean.entity.FlowableErrorLog;
import com.wkclz.micro.flowable.bean.enums.ErrorType;
import com.wkclz.micro.flowable.config.FlowableErrorLogProperties;
import com.wkclz.micro.flowable.service.FlowableErrorLogService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientResponseException;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * FlowableClient 调用切面单元测试（mock ProceedingJoinPoint，client 方法取真实接口注解，
 * 落库开关用真实 FlowableErrorLogProperties）
 * 覆盖：正常透传、返回 null/业务失败/HTTP 异常/通用异常落库与抛错、ErrorType 推导、
 * 落库开关关闭跳过、入参序列化、堆栈记录、错误消息截断、落库失败吞异常
 */
@ExtendWith(MockitoExtension.class)
class FlowableClientAspectTest {

    @Mock
    private FlowableErrorLogService errorLogService;

    @Mock
    private ProceedingJoinPoint pjp;

    @Mock
    private MethodSignature signature;

    @InjectMocks
    private FlowableClientAspect aspect;

    /** 真实配置对象：默认开启堆栈记录，用例内按需关闭 */
    private final FlowableErrorLogProperties properties = new FlowableErrorLogProperties();

    @BeforeEach
    void setUp() throws NoSuchMethodException {
        ReflectionTestUtils.setField(aspect, "errorLogProperties", properties);
        properties.setIncludeStack(1);
        Method method = TaskClient.class.getDeclaredMethod("info", TaskIdReq.class);
        when(signature.getMethod()).thenReturn(method);
        when(signature.getDeclaringType()).thenReturn((Class) TaskClient.class);
        when(pjp.getSignature()).thenReturn(signature);
        TaskIdReq req = new TaskIdReq();
        req.setTaskId("T1");
        when(pjp.getArgs()).thenReturn(new Object[]{req});
    }

    @Test
    void shouldPassThroughWhenCodeOk() throws Throwable {
        R<TaskResp> ok = R.ok(new TaskResp());
        when(pjp.proceed()).thenReturn(ok);

        Object result = aspect.aroundClientCall(pjp);

        assertSame(ok, result);
        verify(errorLogService, never()).insert(any(FlowableErrorLog.class));
    }

    @Test
    void shouldSaveLogAndThrowWhenResultNull() throws Throwable {
        when(pjp.proceed()).thenReturn(null);

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));
        verify(errorLogService).insert(any(FlowableErrorLog.class));
    }

    @Test
    void shouldSaveLogAndThrowWhenBusinessCodeNotOk() throws Throwable {
        when(pjp.proceed()).thenReturn(R.warn("引擎不可用"));

        ValidationException ex = assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));
        assertTrue(ex.getMessage().contains("引擎不可用"));
        verify(errorLogService).insert(any(FlowableErrorLog.class));
    }

    @Test
    void shouldSaveLogAndThrowWhenRestClientException() throws Throwable {
        RestClientResponseException restEx = new RestClientResponseException("boom", 500, "Internal Server Error",
                new HttpHeaders(), "short-body".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
        when(pjp.proceed()).thenThrow(restEx);

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));

        ArgumentCaptor<FlowableErrorLog> captor = ArgumentCaptor.forClass(FlowableErrorLog.class);
        verify(errorLogService).insert(captor.capture());
        FlowableErrorLog errorLog = captor.getValue();
        // GET 接口推导为查询异常，detail 带 httpStatus 与 body，异常堆栈已记录
        assertEquals(ErrorType.QUERY_ERROR.name(), errorLog.getErrorType());
        assertTrue(errorLog.getErrorMessage().contains("httpStatus=500"));
        assertTrue(errorLog.getErrorMessage().contains("short-body"));
        assertNotNull(errorLog.getErrorStack());
        assertEquals("TaskClient#info", errorLog.getClientMethod());
        // 入参已序列化
        assertTrue(errorLog.getRequestData().contains("T1"));
    }

    @Test
    void shouldTruncateLongResponseBody() throws Throwable {
        String longBody = "x".repeat(600);
        RestClientResponseException restEx = new RestClientResponseException("boom", 502, "Bad Gateway",
                new HttpHeaders(), longBody.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
        when(pjp.proceed()).thenThrow(restEx);

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));

        ArgumentCaptor<FlowableErrorLog> captor = ArgumentCaptor.forClass(FlowableErrorLog.class);
        verify(errorLogService).insert(captor.capture());
        // body 截断为 500 字符
        String errorMessage = captor.getValue().getErrorMessage();
        assertTrue(errorMessage.contains("x".repeat(500)));
        assertTrue(errorMessage.indexOf("x".repeat(500)) > 0);
        assertTrue(!errorMessage.contains("x".repeat(501)));
    }

    @Test
    void shouldSaveLogAndThrowWhenGenericException() throws Throwable {
        when(pjp.proceed()).thenThrow(new IllegalStateException("network down"));

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));

        ArgumentCaptor<FlowableErrorLog> captor = ArgumentCaptor.forClass(FlowableErrorLog.class);
        verify(errorLogService).insert(captor.capture());
        assertEquals("network down", captor.getValue().getErrorMessage());
    }

    @Test
    void shouldSkipSaveLogWhenDisabled() throws Throwable {
        properties.setIncludeStack(0);
        when(pjp.proceed()).thenReturn(null);

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));
        verify(errorLogService, never()).insert(any(FlowableErrorLog.class));
    }

    @Test
    void shouldSwallowSaveLogFailure() throws Throwable {
        when(pjp.proceed()).thenReturn(null);
        doThrow(new IllegalStateException("db down")).when(errorLogService).insert(any(FlowableErrorLog.class));

        // 落库失败不影响主异常抛出
        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));
        verify(errorLogService).insert(any(FlowableErrorLog.class));
    }

    @Test
    void shouldSkipRequestDataWhenArgsEmpty() throws Throwable {
        when(pjp.getArgs()).thenReturn(new Object[0]);
        when(pjp.proceed()).thenReturn(null);

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));

        ArgumentCaptor<FlowableErrorLog> captor = ArgumentCaptor.forClass(FlowableErrorLog.class);
        verify(errorLogService).insert(captor.capture());
        // 无入参时不序列化 requestData，非异常路径无堆栈
        assertNull(captor.getValue().getRequestData());
        assertNull(captor.getValue().getErrorStack());
    }

    @Test
    void shouldResolveStartErrorByNamePrefix() throws Throwable {
        Method method = ProcessInstanceClient.class.getDeclaredMethod("start",
                com.wkclz.flowable.client.bean.req.ProcessStartReq.class);
        when(signature.getMethod()).thenReturn(method);
        when(signature.getDeclaringType()).thenReturn((Class) ProcessInstanceClient.class);
        when(pjp.proceed()).thenReturn(null);

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));

        assertEquals(ErrorType.START_ERROR.name(), captureErrorType());
    }

    @Test
    void shouldResolveDeployErrorByNamePrefix() throws Throwable {
        Method method = ProcessDeployClient.class.getDeclaredMethod("deploy",
                com.wkclz.flowable.client.bean.req.ProcessDeployReq.class);
        when(signature.getMethod()).thenReturn(method);
        when(signature.getDeclaringType()).thenReturn((Class) ProcessDeployClient.class);
        when(pjp.proceed()).thenReturn(null);

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));

        assertEquals(ErrorType.DEPLOY_ERROR.name(), captureErrorType());
    }

    @Test
    void shouldResolveDeployErrorForRemovePrefix() throws Throwable {
        Method method = ProcessDeployClient.class.getDeclaredMethod("remove",
                com.wkclz.web.bean.RemoveReq.class, boolean.class);
        when(signature.getMethod()).thenReturn(method);
        when(signature.getDeclaringType()).thenReturn((Class) ProcessDeployClient.class);
        when(pjp.proceed()).thenReturn(null);

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));

        assertEquals(ErrorType.DEPLOY_ERROR.name(), captureErrorType());
    }

    @Test
    void shouldResolveApproveErrorForOtherPost() throws Throwable {
        Method method = TaskClient.class.getDeclaredMethod("complete",
                com.wkclz.flowable.client.bean.req.TaskCompleteReq.class);
        when(signature.getMethod()).thenReturn(method);
        when(signature.getDeclaringType()).thenReturn((Class) TaskClient.class);
        when(pjp.proceed()).thenReturn(null);

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));

        assertEquals(ErrorType.APPROVE_ERROR.name(), captureErrorType());
    }

    private String captureErrorType() {
        ArgumentCaptor<FlowableErrorLog> captor = ArgumentCaptor.forClass(FlowableErrorLog.class);
        verify(errorLogService).insert(captor.capture());
        return captor.getValue().getErrorType();
    }
}
