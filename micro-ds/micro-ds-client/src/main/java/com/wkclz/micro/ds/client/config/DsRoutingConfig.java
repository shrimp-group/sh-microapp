package com.wkclz.micro.ds.client.config;

import com.alibaba.druid.pool.DruidDataSource;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import com.baomidou.dynamic.datasource.provider.DynamicDataSourceProvider;
import com.baomidou.dynamic.datasource.spring.boot.autoconfigure.DynamicDataSourceProperties;
import com.baomidou.dynamic.datasource.spring.boot.autoconfigure.DynamicDataSourcePropertiesCustomizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

import javax.sql.DataSource;
import java.util.List;

/**
 * 动态数据源内核装配：
 * 1) 主库 bean 沿用 spring.datasource.* 建 Druid 池并绑定 spring.datasource.druid.*（宿主 yml 零改动）
 * 2) 路由数据源由本类自装为 @Primary，启动仅注册主库为 primary，强制 strict=true，注解 AOP 关闭
 */
@Slf4j
@Configuration
public class DsRoutingConfig {

    @Bean(initMethod = "init")
    @ConfigurationProperties("spring.datasource.druid")
    @ConditionalOnMissingBean(name = "dataSource")
    public DataSource dataSource(DataSourceProperties properties) {
        log.info("ds primary datasource init, driver: {}", properties.getDriverClassName());
        return properties.initializeDataSourceBuilder().type(DruidDataSource.class).build();
    }

    @Bean
    @Primary
    public DynamicRoutingDataSource dynamicRoutingDataSource(List<DynamicDataSourceProvider> providers,
                                                             DynamicDataSourceProperties properties,
                                                             ObjectProvider<DynamicDataSourcePropertiesCustomizer> customizers,
                                                             DsClientConfig dsClientConfig) {
        // 先应用 customizer 再拷贝属性，保证 strict=true / aop.enabled=false 生效
        List<DynamicDataSourcePropertiesCustomizer> ordered = customizers.orderedStream().toList();
        for (DynamicDataSourcePropertiesCustomizer customizer : ordered) {
            customizer.customize(properties);
        }
        DynamicRoutingDataSource routing = new DynamicRoutingDataSource(providers);
        routing.setPrimary(properties.getPrimary());
        routing.setStrict(properties.getStrict());
        routing.setStrategy(properties.getStrategy());
        routing.setP6spy(properties.getP6spy());
        routing.setSeata(properties.getSeata());
        routing.setGraceDestroy(properties.getGraceDestroy());
        log.info("ds routing datasource assembled, primary: {}, strict: {}, idleSeconds: {}, evictIntervalSeconds: {}",
            properties.getPrimary(), properties.getStrict(), dsClientConfig.getIdleSeconds(), dsClientConfig.getEvictIntervalSeconds());
        return routing;
    }

    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    public DynamicDataSourcePropertiesCustomizer dsPropertiesCustomizer() {
        // 框架强制严格模式：key 未命中抛异常而非静默回退主库；LOWEST_PRECEDENCE 使其在宿主 customizer 之后落笔
        return properties -> {
            properties.setStrict(true);
            properties.getAop().setEnabled(false);
        };
    }

}
