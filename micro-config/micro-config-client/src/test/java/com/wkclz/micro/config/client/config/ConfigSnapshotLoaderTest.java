package com.wkclz.micro.config.client.config;

import com.wkclz.micro.config.client.bean.constant.ConfigConstants;
import com.wkclz.micro.config.client.bean.dto.ConfigSnapshot;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.testsupport.ConfigTestDb;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 共用加载器：全量拉取（已删除行不加载）、url 缺失抛状态异常、JDBC 异常/驱动异常向上传播由调用方容错
 */
class ConfigSnapshotLoaderTest {

    private final ConfigSnapshotLoader loader = new ConfigSnapshotLoader();

    private MockEnvironment environment(String url, String driver) {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty(ConfigConstants.DATASOURCE_URL, url);
        environment.setProperty(ConfigConstants.DATASOURCE_USERNAME, "sa");
        environment.setProperty(ConfigConstants.DATASOURCE_PASSWORD, "");
        if (driver != null) {
            environment.setProperty(ConfigConstants.DATASOURCE_DRIVER, driver);
        }
        return environment;
    }

    @Test
    void loadShouldReturnAllActiveSnapshots() throws SQLException {
        String url = "jdbc:h2:mem:cfg_loader_ok;DB_CLOSE_DELAY=-1";
        ConfigTestDb.insertWithTable(url,
            new ConfigTestDb.Item("cfg.str", "v1", "string", 0),
            new ConfigTestDb.Item("cfg.num", "42", "INT", 0),
            new ConfigTestDb.Item("cfg.gone", "gone", "STRING", 1));
        List<ConfigSnapshot> snapshots = loader.load(environment(url, "org.h2.Driver"));
        assertEquals(2, snapshots.size(), "已删除行不加载");
        assertTrue(snapshots.stream().anyMatch(item -> "cfg.str".equals(item.getKey())
            && "v1".equals(item.getValue()) && ConfigType.STRING.equals(item.getType())));
        assertTrue(snapshots.stream().anyMatch(item -> "cfg.num".equals(item.getKey())
            && "42".equals(item.getValue()) && ConfigType.INT.equals(item.getType())));
    }

    @Test
    void missingOrBlankUrlShouldThrowState() {
        assertThrows(IllegalStateException.class, () -> loader.load(new MockEnvironment()));
        assertThrows(IllegalStateException.class, () -> loader.load(environment("  ", null)));
    }

    @Test
    void tableMissingShouldPropagateSqlException() {
        String url = "jdbc:h2:mem:cfg_loader_missing;DB_CLOSE_DELAY=-1";
        assertThrows(SQLException.class, () -> loader.load(environment(url, null)));
    }

    @Test
    void invalidDriverShouldPropagateSqlException() {
        String url = "jdbc:h2:mem:cfg_loader_driver;DB_CLOSE_DELAY=-1";
        assertThrows(SQLException.class, () -> loader.load(environment(url, "com.not.exist.Driver")));
    }

}
