package com.wkclz.micro.dag.cache;

import com.wkclz.micro.dag.bean.constant.DagChannel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class DagRedisPublisherTest {

    private StringRedisTemplate stringRedisTemplate;
    private DagRedisPublisher publisher;

    @BeforeEach
    void setUp() {
        stringRedisTemplate = mock(StringRedisTemplate.class);
        publisher = new DagRedisPublisher();
        ReflectionTestUtils.setField(publisher, "stringRedisTemplate", stringRedisTemplate);
    }

    @Test
    void publishInterrupt_sendsInstanceNodeKeyOnInterruptChannel() {
        publisher.publishInterrupt("INS-1", "N_a");

        verify(stringRedisTemplate).convertAndSend(DagChannel.INTERRUPT, "INS-1:N_a");
    }

    @Test
    void wakeUp_sendsTimestampOnWakeupChannel() {
        publisher.wakeUp();

        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(stringRedisTemplate).convertAndSend(org.mockito.ArgumentMatchers.eq(DagChannel.WAKEUP), payload.capture());
        assertTrue(payload.getValue().matches("\\d+"));
    }

    @Test
    void publishTriggerRefresh_sendsDagCodeOnTriggerRefreshChannel() {
        publisher.publishTriggerRefresh("dag_1");

        verify(stringRedisTemplate).convertAndSend(DagChannel.TRIGGER_REFRESH, "dag_1");
    }

    @Test
    void publishTriggerRefresh_nullDagCode_sendsEmptyPayload() {
        publisher.publishTriggerRefresh(null);

        verify(stringRedisTemplate).convertAndSend(DagChannel.TRIGGER_REFRESH, "");
    }
}
