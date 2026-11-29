package com.wkclz.micro.dag.service;

import com.wkclz.micro.dag.bean.entity.DagExecutionLog;
import com.wkclz.micro.dag.bean.enums.ExecutionEvent;
import com.wkclz.micro.dag.mapper.DagExecutionLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DagExecutionLogServiceTest {

    private DagExecutionLogService service;
    private DagExecutionLogMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = mock(DagExecutionLogMapper.class);
        when(mapper.insert(any(DagExecutionLog.class))).thenReturn(1);
        service = new DagExecutionLogService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void log7Params_writesEntityAndInserts() {
        service.log("INS-1", "N_a", 2, ExecutionEvent.NODE_LOG, "{\"k\":1}", "步骤日志", "worker-1");

        ArgumentCaptor<DagExecutionLog> cap = ArgumentCaptor.forClass(DagExecutionLog.class);
        verify(mapper).insert(cap.capture());
        DagExecutionLog entity = cap.getValue();
        assertEquals("INS-1", entity.getInstanceCode());
        assertEquals("N_a", entity.getNodeCode());
        assertEquals(2, entity.getAttempt());
        assertEquals("NODE_LOG", entity.getEvent());
        assertEquals("{\"k\":1}", entity.getDetailJson());
        assertEquals("步骤日志", entity.getLogText());
        assertEquals("worker-1", entity.getWorker());
    }

    @Test
    void log6Params_logTextDefaultsNull() {
        service.log("INS-1", "N_a", 1, ExecutionEvent.SUCCESS, null, "worker-1");

        ArgumentCaptor<DagExecutionLog> cap = ArgumentCaptor.forClass(DagExecutionLog.class);
        verify(mapper).insert(cap.capture());
        assertEquals("SUCCESS", cap.getValue().getEvent());
        assertEquals(null, cap.getValue().getLogText());
    }

    @Test
    void listByNode_and_listByInstance_delegateToMapper() {
        when(mapper.listByNode("INS-1", "N_a")).thenReturn(List.of(new DagExecutionLog()));
        when(mapper.listByInstanceCode("INS-1")).thenReturn(List.of());

        assertEquals(1, service.listByNode("INS-1", "N_a").size());
        assertEquals(0, service.listByInstance("INS-1").size());
    }
}
