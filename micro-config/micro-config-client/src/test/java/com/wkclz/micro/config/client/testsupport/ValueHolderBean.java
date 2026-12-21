package com.wkclz.micro.config.client.testsupport;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 测试专用 @Value 注入 bean：验证启动期 DB 配置注入与变更后动态刷新
 */
@Component
public class ValueHolderBean {

    @Value("${cfg.it}")
    private String configValue;

    public String getConfigValue() {
        return configValue;
    }

}
