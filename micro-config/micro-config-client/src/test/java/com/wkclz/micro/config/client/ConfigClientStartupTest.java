package com.wkclz.micro.config.client;

import com.wkclz.micro.config.client.api.ConfigApi;
import com.wkclz.micro.config.client.event.ConfigRefreshEvent;
import com.wkclz.micro.config.client.testsupport.ConfigClientTestApplication;
import com.wkclz.micro.config.client.testsupport.ConfigTestDb;
import com.wkclz.micro.config.client.testsupport.ValueHolderBean;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 端到端装配：spring.factories 注册的 EnvironmentPostProcessor 启动期加载快照 →
 * PropertySource 最高优先级注入 @Value → manager 落库发布信号事件 → client 自拉查库 diff 刷新快照 → 动态刷新。
 * 以 SpringApplication 手动启动而非 @SpringBootTest：sh-spring 的 EncryptablePropertySource 非 MapPropertySource，
 * Boot 4.2 的 SpringBootTestRandomPortContextCustomizer 对 Inlined Test Properties 强转会失败
 */
class ConfigClientStartupTest {

    @Test
    void startupShouldLoadSnapshotAndRefreshOnUpdate() {
        String url = "jdbc:h2:mem:cfg_startup;DB_CLOSE_DELAY=-1";
        ConfigTestDb.insertWithTable(url, new ConfigTestDb.Item("cfg.it", "from-db", "STRING", 0));
        ConfigurableApplicationContext context = new SpringApplicationBuilder(ConfigClientTestApplication.class)
            .web(WebApplicationType.NONE)
            .properties("spring.main.banner-mode=off",
                "spring.datasource.url=" + url,
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.datasource.driver-class-name=org.h2.Driver")
            .run();
        try {
            ValueHolderBean bean = context.getBean(ValueHolderBean.class);
            assertEquals("from-db", bean.getConfigValue(), "启动期 @Value 直读 DB 配置");
            ConfigApi api = context.getBean(ConfigApi.class);
            assertEquals("from-db", api.get("cfg.it"));
            assertEquals("from-db", api.getString("cfg.it", "fallback"));
            assertEquals("fallback", api.get("not.exist", "fallback"));

            // 模拟 manager：落库提交后发布无参信号事件，client 收到信号自行查库重拉并按 diff 刷新 @Value
            ConfigTestDb.insertWithTable(url, new ConfigTestDb.Item("cfg.it", "refreshed", "STRING", 0));
            context.publishEvent(new ConfigRefreshEvent());
            assertEquals("refreshed", bean.getConfigValue(), "变更后 @Value 动态刷新");
            assertEquals("refreshed", api.get("cfg.it"));
        } finally {
            context.close();
        }
    }

}
