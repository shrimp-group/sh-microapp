package com.wkclz.micro.config.client;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.ComponentScan;

/**
 * 配置中心 client 自动配置：运行时取值与 @Value 动态刷新能力，使用方唯一依赖。
 */
@AutoConfiguration
@ComponentScan(basePackages = {"com.wkclz.micro.config.client"})
public class ConfigClientAutoConfig {
}
