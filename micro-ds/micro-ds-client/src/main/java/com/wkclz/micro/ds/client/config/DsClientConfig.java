package com.wkclz.micro.ds.client.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Description: 动态数据源 client 配置
 * @author wangkaicun
 */
@Data
@Component
@ConfigurationProperties(prefix = "micro-ds")
public class DsClientConfig {

    /**
     * 密码 AES 密钥，未配置则密码明文存储
     */
    private String aesKey;

    /**
     * 动态池空闲回收阈值（秒），0 表示不回收
     */
    private Integer idleSeconds = 600;

    /**
     * 空闲回收扫描间隔（秒）
     */
    private Integer evictIntervalSeconds = 60;

}
