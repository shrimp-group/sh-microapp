package com.wkclz.micro.k8s.rest;

import com.wkclz.micro.k8s.bean.req.K8sPodLogReq;
import com.wkclz.micro.k8s.service.K8sPodLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class K8sPodRestTest {

    @Mock
    private K8sPodLogService k8sPodLogService;

    @InjectMocks
    private K8sPodRest rest;

    @Test
    void podLogShouldReturnEmitterFromService() {
        SseEmitter emitter = mock(SseEmitter.class);
        when(k8sPodLogService.stream(org.mockito.ArgumentMatchers.argThat(
                req -> "c1".equals(req.getClusterName()) && "ns1".equals(req.getNamespace())
                        && "p1".equals(req.getName())))).thenReturn(emitter);

        K8sPodLogReq req = new K8sPodLogReq();
        req.setClusterName("c1");
        req.setNamespace("ns1");
        req.setName("p1");

        assertSame(emitter, rest.podLog(req));
    }
}
