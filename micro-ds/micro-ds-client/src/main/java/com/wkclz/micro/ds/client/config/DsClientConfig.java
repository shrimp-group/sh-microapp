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

    /**
     * 建池限时等待秒数，超时抛异常但建池任务继续；0 表示不限时（同步等待至完成）
     */
    private Integer createWaitTimeout = 5;

    /**
     * 建池失败冷却秒数，冷却期内快速失败不查库不建池；0 表示关闭熔断
     */
    private Integer failureCooldownSeconds = 30;

    /**
     * 动态池数量上限，达到上限先淘汰无引用且最久未访问的池；0 表示无上限
     */
    private Integer maxActiveDataSources = 64;

}
