package com.wkclz.micro.ds.client.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

/**
 * 强制关闭 baomidou 注解 AOP（@DS）：其 advisor 的开关条件 @ConditionalOnProperty 读取 Environment
 * （matchIfMissing=true），属性 Bean 上的 aop.enabled 不参与判定，故以最高优先级属性覆盖，宿主无法开启
 */
@Slf4j
public class DsEnvironmentPostProcessor implements EnvironmentPostProcessor {

    static final String PROPERTY_SOURCE_NAME = "micro-ds";
    static final String AOP_ENABLED = "spring.datasource.dynamic.aop.enabled";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, Map.of(AOP_ENABLED, "false")));
        log.info("ds annotation aop disabled");
    }

}
