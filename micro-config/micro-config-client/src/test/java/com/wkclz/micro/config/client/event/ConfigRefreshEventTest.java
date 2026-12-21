package com.wkclz.micro.config.client.event;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 刷新事件：无 payload 进程内信号事件，可无参构造
 */
class ConfigRefreshEventTest {

    @Test
    void shouldCreateSignalEventWithoutPayload() {
        assertNotNull(new ConfigRefreshEvent(), "信号事件仅表示配置已变更，不携带 keys");
    }

}
