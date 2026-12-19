package com.wkclz.micro.ds.client.config;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.wkclz.micro.ds.client.bean.constant.DsConstants;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * aes-key 来源约束测试：未配置不告警、配置文件来源告警、环境变量来源不告警、Boot configurationProperties 适配源跳过
 */
class DsAesKeySourceCheckerTest {

    private final DsAesKeySourceChecker checker = new DsAesKeySourceChecker();

    @Test
    void unconfiguredShouldNotWarn() {
        ListAppender<ILoggingEvent> appender = attach();
        try {
            checker.setEnvironment(new MockEnvironment());
            checker.checkAesKeySource();
        } finally {
            detach(appender);
        }
        assertNull(checker.resolveWarning());
        assertEquals(0, appender.list.size(), "未配置不告警");
    }

    @Test
    void configSourceShouldWarnForEnvironmentVariableInjection() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty(DsConstants.AES_KEY_PROPERTY, "1234567890abcdef");
        ListAppender<ILoggingEvent> appender = attach();
        try {
            checker.setEnvironment(environment);
            checker.checkAesKeySource();
        } finally {
            detach(appender);
        }
        assertEquals(1, appender.list.size());
        assertEquals(Level.WARN, appender.list.get(0).getLevel());

        String warning = checker.resolveWarning();
        assertNotNull(warning);
        assertTrue(warning.contains(DsConstants.AES_KEY_PROPERTY));
        assertFalse(warning.contains(DsConstants.SYSTEM_ENVIRONMENT_SOURCE));
    }

    @Test
    void systemEnvironmentSourceShouldNotWarn() {
        MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource(
            DsConstants.SYSTEM_ENVIRONMENT_SOURCE, Map.of("MICRO_DS_AES_KEY", "1234567890abcdef")));
        checker.setEnvironment(environment);
        assertNull(checker.resolveWarning());
    }

    @Test
    void configurationPropertiesAdapterShouldBeSkipped() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty(DsConstants.AES_KEY_PROPERTY, "1234567890abcdef");
        // 模拟 Boot 附加的 configurationProperties 适配源：不应被识别为实际来源
        ConfigurationPropertySources.attach(environment);
        checker.setEnvironment(environment);
        String warning = checker.resolveWarning();
        assertNotNull(warning);
        assertFalse(warning.contains("configurationProperties"), "适配源应被跳过，落到真实属性源");
    }

    private ListAppender<ILoggingEvent> attach() {
        Logger logger = (Logger) LoggerFactory.getLogger(DsAesKeySourceChecker.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private void detach(ListAppender<ILoggingEvent> appender) {
        Logger logger = (Logger) LoggerFactory.getLogger(DsAesKeySourceChecker.class);
        logger.detachAppender(appender);
        appender.stop();
    }

}
