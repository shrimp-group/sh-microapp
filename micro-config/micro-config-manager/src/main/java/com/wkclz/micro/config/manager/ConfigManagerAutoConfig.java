package com.wkclz.micro.config.manager;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * 配置中心 manager 自动配置：config_item 维护端，变更后发布进程内 ConfigRefreshEvent 通知 client。
 */
@Configuration
@ComponentScan(basePackages = {"com.wkclz.micro.config.manager"})
@MapperScan(basePackages = {"com.wkclz.micro.config.manager.mapper"})
public class ConfigManagerAutoConfig {
}
