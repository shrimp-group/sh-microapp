package com.wkclz.micro.ds.manager.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Description: 动态数据源 manager 配置（与 client 的 DsClientConfig 同前缀，按字段各自绑定）
 * @author wangkaicun
 */
@Data
@Component
@ConfigurationProperties(prefix = "micro-ds")
public class DsManagerConfig {

    /**
     * 自动生成编码的前缀
     */
    private String codePrefix = "ds_";

}
