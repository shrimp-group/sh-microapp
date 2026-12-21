package com.wkclz.micro.config.client.config;

import com.wkclz.micro.config.client.bean.constant.ConfigConstants;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.service.ConfigSnapshotHolder;
import com.wkclz.micro.config.client.testsupport.ConfigTestDb;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 启动期快照装配：加载成功注册属性源并暂存快照、url 缺失/表缺失/非法类型/无效驱动均 warn 跳过
 */
class ConfigEnvironmentPostProcessorTest {

    private final ConfigEnvironmentPostProcessor processor = new ConfigEnvironmentPostProcessor();

    @AfterEach
    void cleanup() {
        ConfigSnapshotHolder.offerStartup(null, null);
    }

    @Test
    void missingOrBlankUrlShouldSkip() {
        ConfigurableEnvironment missing = new MockEnvironment();
        processor.postProcessEnvironment(missing, null);
        assertNull(missing.getPropertySources().get(ConfigConstants.PROPERTY_SOURCE_NAME));
        assertNull(ConfigSnapshotHolder.takeStartupSnapshots());
        assertNull(ConfigSnapshotHolder.takeStartupPropertySource());

        MockEnvironment blank = new MockEnvironment();
        blank.setProperty(ConfigConstants.DATASOURCE_URL, "  ");
        processor.postProcessEnvironment(blank, null);
        assertNull(blank.getPropertySources().get(ConfigConstants.PROPERTY_SOURCE_NAME));
    }

    @Test
    void loadSuccessShouldRegisterAndOffer() {
        String url = "jdbc:h2:mem:cfg_epp_ok;DB_CLOSE_DELAY=-1";
        ConfigTestDb.insertWithTable(url,
            new ConfigTestDb.Item("cfg.str", "v1", "string", 0),
            new ConfigTestDb.Item("cfg.num", "42", "INT", 0),
            new ConfigTestDb.Item("cfg.gone", "gone", "STRING", 1));
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty(ConfigConstants.DATASOURCE_URL, url);
        environment.setProperty(ConfigConstants.DATASOURCE_USERNAME, "sa");
        environment.setProperty(ConfigConstants.DATASOURCE_PASSWORD, "");
        environment.setProperty(ConfigConstants.DATASOURCE_DRIVER, "org.h2.Driver");
        processor.postProcessEnvironment(environment, null);
        ConfigPropertySource source = (ConfigPropertySource) environment
            .getPropertySources().get(ConfigConstants.PROPERTY_SOURCE_NAME);
        assertNotNull(source);
        assertEquals("v1", source.valueView().get("cfg.str"));
        assertEquals("42", source.valueView().get("cfg.num"));
        assertFalse(source.containsProperty("cfg.gone"), "已删除行不加载");
        assertTrue(source.containsProperty("cfg.str"));
        var pending = ConfigSnapshotHolder.takeStartupSnapshots();
        assertNotNull(ConfigSnapshotHolder.takeStartupPropertySource(), "属性源已暂存");
        assertEquals(2, pending.size());
        assertTrue(pending.stream().anyMatch(item -> "cfg.str".equals(item.getKey())));
        assertTrue(pending.stream().anyMatch(item -> ConfigType.STRING.equals(item.getType())));
        assertNull(ConfigSnapshotHolder.takeStartupSnapshots(), "暂存取走后清空");
        assertNull(ConfigSnapshotHolder.takeStartupPropertySource(), "暂存取走后清空");
    }

    @Test
    void missingTableShouldSkip() {
        String url = "jdbc:h2:mem:cfg_epp_missing;DB_CLOSE_DELAY=-1";
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty(ConfigConstants.DATASOURCE_URL, url);
        environment.setProperty(ConfigConstants.DATASOURCE_USERNAME, "sa");
        environment.setProperty(ConfigConstants.DATASOURCE_PASSWORD, "");
        processor.postProcessEnvironment(environment, null);
        assertNull(environment.getPropertySources().get(ConfigConstants.PROPERTY_SOURCE_NAME));
        assertNull(ConfigSnapshotHolder.takeStartupSnapshots());
    }

    @Test
    void invalidTypeShouldSkip() {
        String url = "jdbc:h2:mem:cfg_epp_badtype;DB_CLOSE_DELAY=-1";
        ConfigTestDb.insertWithTable(url, new ConfigTestDb.Item("cfg.bad", "v", "BAD", 0));
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty(ConfigConstants.DATASOURCE_URL, url);
        environment.setProperty(ConfigConstants.DATASOURCE_USERNAME, "sa");
        environment.setProperty(ConfigConstants.DATASOURCE_PASSWORD, "");
        processor.postProcessEnvironment(environment, null);
        assertNull(environment.getPropertySources().get(ConfigConstants.PROPERTY_SOURCE_NAME));
        assertNull(ConfigSnapshotHolder.takeStartupSnapshots());
    }

    @Test
    void invalidDriverShouldSkip() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty(ConfigConstants.DATASOURCE_URL, "jdbc:h2:mem:cfg_epp_driver;DB_CLOSE_DELAY=-1");
        environment.setProperty(ConfigConstants.DATASOURCE_DRIVER, "com.not.exist.Driver");
        processor.postProcessEnvironment(environment, null);
        assertNull(environment.getPropertySources().get(ConfigConstants.PROPERTY_SOURCE_NAME));
        assertNull(ConfigSnapshotHolder.takeStartupSnapshots());
    }

}
