package com.wkclz.micro.config.client;

import com.wkclz.micro.config.client.api.ConfigApi;
import com.wkclz.micro.config.client.bean.enums.ConfigType;
import com.wkclz.micro.config.client.event.ConfigRefreshEvent;
import com.wkclz.micro.config.client.service.ConfigSnapshotHolder;
import com.wkclz.micro.config.client.testsupport.ConfigClientTestApplication;
import com.wkclz.micro.config.client.testsupport.ConfigTestDb;
import com.wkclz.micro.config.client.testsupport.ValueHolderBean;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 端到端装配：spring.factories 注册的 EnvironmentPostProcessor 启动期加载快照 →
 * PropertySource 最高优先级注入 @Value → manager 变更（holder 更新 + 事件）后动态刷新。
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

            // 模拟 manager：落库后更新快照容器并发布刷新事件
            context.getBean(ConfigSnapshotHolder.class).update("cfg.it", "refreshed", ConfigType.STRING);
            context.publishEvent(new ConfigRefreshEvent(Set.of("cfg.it")));
            assertEquals("refreshed", bean.getConfigValue(), "变更后 @Value 动态刷新");
            assertEquals("refreshed", api.get("cfg.it"));
        } finally {
            context.close();
        }
    }

}
