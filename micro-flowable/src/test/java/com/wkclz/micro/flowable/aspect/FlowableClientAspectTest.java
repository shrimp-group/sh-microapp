package com.wkclz.micro.flowable.aspect;

import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.flowable.client.bean.req.HistoryPageReq;
import com.wkclz.flowable.client.bean.req.InstanceIdReq;
import com.wkclz.flowable.client.bean.req.InstanceWithdrawReq;
import com.wkclz.flowable.client.bean.req.ProcInsIdsReq;
import com.wkclz.flowable.client.bean.req.ProcessStartReq;
import com.wkclz.flowable.client.bean.req.ProcessTerminateReq;
import com.wkclz.flowable.client.bean.req.TaskCompleteReq;
import com.wkclz.flowable.client.bean.req.TaskDelegateReq;
import com.wkclz.flowable.client.bean.req.TaskIdReq;
import com.wkclz.flowable.client.bean.req.TaskRejectReq;
import com.wkclz.flowable.client.bean.req.TaskTransferReq;
import com.wkclz.flowable.client.bean.resp.TaskResp;
import com.wkclz.flowable.client.flowable.ProcessDeployClient;
import com.wkclz.flowable.client.flowable.ProcessInstanceClient;
import com.wkclz.flowable.client.flowable.TaskClient;
import com.wkclz.micro.flowable.bean.entity.FlowableApply;
import com.wkclz.micro.flowable.bean.entity.FlowableErrorLog;
import com.wkclz.micro.flowable.bean.enums.ErrorType;
import com.wkclz.micro.flowable.config.FlowableErrorLogProperties;
import com.wkclz.micro.flowable.service.FlowableApplyService;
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
import java.util.Arrays;
import java.util.List;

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
 * enabled 总开关关闭跳过、includeStack 仅控堆栈、入参序列化、关联字段（procInsId/taskId/applyId）提取、
 * 堆栈记录、错误消息截断、落库失败吞异常
 */
@ExtendWith(MockitoExtension.class)
class FlowableClientAspectTest {

    @Mock
    private FlowableErrorLogService errorLogService;

    @Mock
    private FlowableApplyService applyService;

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
        properties.setEnabled(1);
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
        // GET 接口推导为查询异常，detail 带 httpStatus 与 body，异常堆栈已记录，任务 ID 已回填
        assertEquals(ErrorType.QUERY_ERROR.name(), errorLog.getErrorType());
        assertTrue(errorLog.getErrorMessage().contains("httpStatus=500"));
        assertTrue(errorLog.getErrorMessage().contains("short-body"));
        assertNotNull(errorLog.getErrorStack());
        assertEquals("TaskClient#info", errorLog.getClientMethod());
        assertEquals("T1", errorLog.getTaskId());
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
    void shouldSkipSaveLogWhenEnabledZero() throws Throwable {
        properties.setEnabled(0);
        when(pjp.proceed()).thenReturn(null);

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));
        verify(errorLogService, never()).insert(any(FlowableErrorLog.class));
    }

    @Test
    void shouldSaveLogWithoutStackWhenIncludeStackZero() throws Throwable {
        properties.setIncludeStack(0);
        when(pjp.proceed()).thenThrow(new IllegalStateException("network down"));

        assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));

        ArgumentCaptor<FlowableErrorLog> captor = ArgumentCaptor.forClass(FlowableErrorLog.class);
        verify(errorLogService).insert(captor.capture());
        // includeStack 仅控堆栈，日志本体仍落库
        assertEquals("network down", captor.getValue().getErrorMessage());
        assertNull(captor.getValue().getErrorStack());
    }

    @Test
    void shouldFillRefsByRequestType() throws Throwable {
        when(pjp.proceed()).thenReturn(null);
        InstanceIdReq instanceReq = new InstanceIdReq();
        instanceReq.setProcessInstanceId("PI1");
        InstanceWithdrawReq withdrawReq = new InstanceWithdrawReq();
        withdrawReq.setProcessInstanceId("PI2");
        ProcessTerminateReq terminateReq = new ProcessTerminateReq();
        terminateReq.setProcessInstanceId("PI3");
        ProcInsIdsReq multiReq = new ProcInsIdsReq();
        multiReq.setProcessInstanceIds(List.of("PI4", "PI9"));
        ProcInsIdsReq emptyReq = new ProcInsIdsReq();
        emptyReq.setProcessInstanceIds(List.of());
        HistoryPageReq historyReq = new HistoryPageReq();
        historyReq.setProcInsId("PI5");
        ProcessStartReq startReq = new ProcessStartReq();
        TaskIdReq taskReq = new TaskIdReq();
        taskReq.setTaskId("T1");
        TaskCompleteReq completeReq = new TaskCompleteReq();
        completeReq.setTaskId("T2");
        TaskRejectReq rejectReq = new TaskRejectReq();
        rejectReq.setTaskId("T3");
        TaskTransferReq transferReq = new TaskTransferReq();
        transferReq.setTaskId("T4");
        TaskDelegateReq delegateReq = new TaskDelegateReq();
        delegateReq.setTaskId("T5");
        com.wkclz.flowable.client.bean.req.TaskPageReq taskPageReq = new com.wkclz.flowable.client.bean.req.TaskPageReq();

        FlowableApply apply = new FlowableApply();
        apply.setId(7L);
        when(applyService.selectByProcInsId("PI1")).thenReturn(apply);

        List<Object> reqs = List.of(instanceReq, withdrawReq, terminateReq, multiReq, emptyReq,
                historyReq, startReq, taskReq, completeReq, rejectReq, transferReq, delegateReq, taskPageReq);
        List<String> expectedProcInsIds = Arrays.asList("PI1", "PI2", "PI3", "PI4", null, "PI5", null, null, null, null, null, null, null);
        List<String> expectedTaskIds = Arrays.asList(null, null, null, null, null, null, null, "T1", "T2", "T3", "T4", "T5", null);

        for (int i = 0; i < reqs.size(); i++) {
            when(pjp.getArgs()).thenReturn(new Object[]{reqs.get(i)});
            assertThrows(ValidationException.class, () -> aspect.aroundClientCall(pjp));
        }

        ArgumentCaptor<FlowableErrorLog> captor = ArgumentCaptor.forClass(FlowableErrorLog.class);
        verify(errorLogService, org.mockito.Mockito.times(reqs.size())).insert(captor.capture());
        List<FlowableErrorLog> logs = captor.getAllValues();
        for (int i = 0; i < reqs.size(); i++) {
            assertEquals(expectedProcInsIds.get(i), logs.get(i).getProcInsId(), "procInsId mismatch at row " + i);
            assertEquals(expectedTaskIds.get(i), logs.get(i).getTaskId(), "taskId mismatch at row " + i);
        }
        // 仅 instanceReq 命中申请单回填，5 种带 procInsId 的入参各触发一次反查
        assertEquals(7L, logs.get(0).getApplyId());
        assertNull(logs.get(1).getApplyId());
        org.mockito.Mockito.verify(applyService, org.mockito.Mockito.times(5)).selectByProcInsId(any());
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
