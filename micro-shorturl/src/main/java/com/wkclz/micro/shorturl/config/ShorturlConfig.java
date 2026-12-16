package com.wkclz.micro.shorturl.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Description: 短网址模块配置
 * @author wangkaicun
 */
@Data
@Component
@ConfigurationProperties(prefix = "micro-shorturl")
public class ShorturlConfig {

    /**
     * 短链域名如 https://s.example.com，未配置回退请求 Host
     */
    private String domain;

    /**
     * 短码长度 6~8 冲突自动升位至 8
     */
    private Integer codeLength = 6;

}
