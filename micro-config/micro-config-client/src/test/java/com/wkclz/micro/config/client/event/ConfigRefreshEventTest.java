package com.wkclz.micro.config.client.event;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * 刷新事件：key 集合暴露
 */
class ConfigRefreshEventTest {

    @Test
    void shouldExposeKeys() {
        Set<String> keys = Set.of("a", "b");
        ConfigRefreshEvent event = new ConfigRefreshEvent(keys);
        assertSame(keys, event.getKeys());
    }

}
