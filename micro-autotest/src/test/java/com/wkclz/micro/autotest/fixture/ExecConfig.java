package com.wkclz.micro.autotest.fixture;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

/**
 * 测试执行 fixture：MockMvc 用的最小 Web MVC 配置（仅注册 ExecController）
 */
@Configuration
@EnableWebMvc
public class ExecConfig {

    @Bean
    public ExecController execController() {
        return new ExecController();
    }
}
