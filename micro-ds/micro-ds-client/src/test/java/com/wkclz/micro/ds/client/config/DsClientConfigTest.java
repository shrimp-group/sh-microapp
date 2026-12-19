package com.wkclz.micro.ds.client.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * client 配置默认值与 setter 测试
 */
class DsClientConfigTest {

    @Test
    void defaultsShouldMatchSpec() {
        DsClientConfig config = new DsClientConfig();
        assertEquals(5, config.getCreateWaitTimeout());
        assertEquals(30, config.getFailureCooldownSeconds());
        assertEquals(64, config.getMaxActiveDataSources());
    }

    @Test
    void settersShouldOverrideDefaults() {
        DsClientConfig config = new DsClientConfig();
        config.setCreateWaitTimeout(0);
        config.setFailureCooldownSeconds(0);
        config.setMaxActiveDataSources(0);
        assertEquals(0, config.getCreateWaitTimeout());
        assertEquals(0, config.getFailureCooldownSeconds());
        assertEquals(0, config.getMaxActiveDataSources());
    }

}
