package com.wkclz.micro.config.client.testsupport;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 测试专用启动类：micro-config-client 为库模块，仅测试上下文使用；
 * 基包不含 client 包，client 仅经自动配置装配，与宿主引入方式一致
 */
@SpringBootApplication
public class ConfigClientTestApplication {
}
