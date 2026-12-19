package com.wkclz.micro.ds.client.config;

import com.alibaba.druid.pool.DruidDataSource;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.exception.CannotFindDataSourceException;
import com.baomidou.dynamic.datasource.spring.boot.autoconfigure.DynamicDataSourceProperties;
import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.helper.DsPasswordHelper;
import com.wkclz.micro.ds.client.mapper.DsSourceReadMapper;
import com.wkclz.micro.ds.testsupport.DsClientTestApplication;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;

import javax.sql.DataSource;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 内核装配测试：上下文启动、路由为 @Primary 且 strict、仅注册主库为 primary、注解 AOP 关闭；
 * 兼顾只读 Mapper 与密码解密的集成校验。
 * 以 SpringApplication 手动启动而非 @SpringBootTest：sh-spring 的 EncryptablePropertySource 非 MapPropertySource，
 * Boot 4.2 的 SpringBootTestRandomPortContextCustomizer 对 Inlined Test Properties 强转会失败
 */
class DsRoutingConfigTest {

    private static ConfigurableApplicationContext context;

    private JdbcTemplate jdbcTemplate;

    @BeforeAll
    static void startContext() {
        context = new SpringApplicationBuilder(DsClientTestApplication.class)
            .web(WebApplicationType.NONE)
            .properties("spring.main.banner-mode=off")
            .run();
    }

    @AfterAll
    static void closeContext() {
        context.close();
    }

    @BeforeEach
    void cleanTable() {
        jdbcTemplate = context.getBean(JdbcTemplate.class);
        jdbcTemplate.update("delete from ds_source");
    }

    @Test
    void dataSourceBeanShouldBeDruidPrimaryOfRouting() {
        DynamicRoutingDataSource routing = routing();
        DataSource main = context.getBean("dataSource", DataSource.class);
        assertInstanceOf(DruidDataSource.class, main);
        assertEquals(routing, context.getBean(DataSource.class));
        assertEquals(1, routing.getDataSources().size());
        assertTrue(routing.getDataSources().containsKey("master"));
        assertEquals(main, routing.getDataSource("master"));
        assertEquals(main, context.getBean(DsPrimaryDataSourceProvider.class).loadDataSources().get("master"));
    }

    @Test
    void routingShouldRouteToPrimary() throws Exception {
        try (var conn = routing().getConnection();
             var stmt = conn.createStatement();
             var rs = stmt.executeQuery("select count(*) from ds_source")) {
            assertTrue(rs.next());
            assertEquals(0, rs.getLong(1));
        }
    }

    @Test
    void strictShouldRejectUnknownKeyWithoutFallback() {
        DynamicDataSourceContextHolder.push("not_exist");
        try {
            assertThrows(CannotFindDataSourceException.class, () -> routing().getConnection());
        } finally {
            DynamicDataSourceContextHolder.clear();
        }
        assertNull(DynamicDataSourceContextHolder.peek());
    }

    @Test
    void strictAndAopShouldBeForced() {
        DynamicDataSourceProperties properties = context.getBean(DynamicDataSourceProperties.class);
        assertEquals(Boolean.TRUE, properties.getStrict());
        assertEquals(Boolean.FALSE, properties.getAop().getEnabled());
        assertFalse(context.containsBean("dynamicDatasourceAnnotationAdvisor"));
    }

    @Test
    void environmentPostProcessorShouldOverrideHostAopSetting() {
        MockEnvironment environment = new MockEnvironment().withProperty(DsEnvironmentPostProcessor.AOP_ENABLED, "true");
        new DsEnvironmentPostProcessor().postProcessEnvironment(environment, null);
        assertEquals("false", environment.getProperty(DsEnvironmentPostProcessor.AOP_ENABLED));
    }

    @Test
    void clientConfigShouldBindYml() {
        DsClientConfig config = context.getBean(DsClientConfig.class);
        assertEquals("1234567890abcdef", config.getAesKey());
        assertEquals(600, config.getIdleSeconds());
        assertEquals(60, config.getEvictIntervalSeconds());
        assertEquals(5, config.getCreateWaitTimeout());
        assertEquals(30, config.getFailureCooldownSeconds());
        assertEquals(64, config.getMaxActiveDataSources());
    }

    @Test
    void aesKeyFromYmlShouldWarnForEnvironmentVariableInjection() {
        // 测试 yml 配置的 aes-key 来源于 applicationConfig 属性源：应产出告警；
        // Boot 附加的 configurationProperties 适配源被跳过，不作为实际来源
        String warning = context.getBean(DsAesKeySourceChecker.class).resolveWarning();
        assertNotNull(warning);
        assertFalse(warning.contains("configurationProperties"));
        assertTrue(warning.contains("micro-ds.aes-key"));
    }

    @Test
    void readMapperShouldReturnOnlyEnabledOrMatchedRows() {
        insert("order_db", "订单库", 1, 0, 3);
        insert("log_db", "日志库", 1, 1, 5);
        insert("cache_db", "缓存库", 0, 0, 7);
        DsSourceReadMapper mapper = context.getBean(DsSourceReadMapper.class);

        DsSource ds = mapper.selectByCode("order_db");
        assertEquals("order_db", ds.getDsCode());
        assertEquals("订单库", ds.getDsName());
        assertEquals("MYSQL", ds.getDbType());
        assertEquals("h", ds.getHost());
        assertEquals(3306, ds.getPort());
        assertEquals("order", ds.getDatabaseName());
        assertEquals("root", ds.getUsername());
        assertEquals("secret", ds.getPassword());
        assertEquals("[{\"key\":\"useSSL\",\"value\":\"false\"}]", ds.getConnectParams());
        assertEquals(1, ds.getReadonly());
        assertEquals(1, ds.getStatus());
        assertEquals(2, ds.getSort());
        assertEquals("nobody", ds.getCreateBy());
        assertEquals(3, ds.getVersion());
        assertNull(mapper.selectByCode("log_db"));

        List<DsSource> enabled = mapper.selectEnabled();
        assertEquals(1, enabled.size());
        assertEquals("order_db", enabled.get(0).getDsCode());
    }

    @Test
    void passwordHelperShouldDecryptWithConfiguredKey() {
        DsPasswordHelper helper = context.getBean(DsPasswordHelper.class);
        assertEquals("pwd#1", helper.decrypt(helper.encrypt("pwd#1")));
    }

    private static DynamicRoutingDataSource routing() {
        return context.getBean(DynamicRoutingDataSource.class);
    }

    private void insert(String dsCode, String dsName, int status, int deleted, int version) {
        jdbcTemplate.update("insert into ds_source(ds_code, ds_name, db_type, host, port, database_name, username, password,"
                + " connect_params, readonly, status, sort, version, deleted) values (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            dsCode, dsName, "MYSQL", "h", 3306, dsCode.replace("_db", ""), "root", "secret",
            "[{\"key\":\"useSSL\",\"value\":\"false\"}]", 1, status, 2, version, deleted);
    }

}
