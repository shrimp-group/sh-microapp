package com.wkclz.micro.config.client.bean.constant;

/**
 * Description: 配置中心 client 常量
 * @author wangkaicun
 */
public interface ConfigConstants {

    /**
     * 配置快照 PropertySource 名称（Environment 最高优先级）
     */
    String PROPERTY_SOURCE_NAME = "microConfigPropertySource";

    /**
     * config_item 全量快照查询 SQL（Prepared 归集，无参数）
     */
    String SNAPSHOT_SQL = "SELECT config_key, config_value, config_type FROM config_item WHERE deleted = 0";

    /**
     * 日志前缀
     */
    String LOG_PREFIX = "micro-config";

    /**
     * 主库连接配置键（启动期原生 JDBC 读取）
     */
    String DATASOURCE_URL = "spring.datasource.url";
    String DATASOURCE_USERNAME = "spring.datasource.username";
    String DATASOURCE_PASSWORD = "spring.datasource.password";
    String DATASOURCE_DRIVER = "spring.datasource.driver-class-name";

    /**
     * @Value 占位符提取正则（${key:default} 的 key 部分）
     */
    String PLACEHOLDER_REGEX = "\\$\\{([^}]+)}";

    /**
     * 轮询刷新间隔配置键（秒，支持小数，<=0 关闭轮询）
     */
    String REFRESH_INTERVAL_KEY = "micro-config.refresh-interval";

    /**
     * 轮询刷新间隔默认值（秒）
     */
    double REFRESH_INTERVAL_DEFAULT = 30;

    /**
     * 轮询线程名
     */
    String POLLING_THREAD_NAME = "micro-config-polling";

}
