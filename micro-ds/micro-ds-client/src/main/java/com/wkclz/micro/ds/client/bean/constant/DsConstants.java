package com.wkclz.micro.ds.client.bean.constant;

/**
 * Description: 动态数据源 client 常量
 * @author wangkaicun
 */
public interface DsConstants {

    /**
     * 建池专用线程池大小（固定 daemon 池）
     */
    int CREATE_POOL_THREADS = 4;

    /**
     * 建池线程名前缀（ds-create-%d）
     */
    String CREATE_THREAD_NAME_PREFIX = "ds-create-";

    /**
     * 空闲回收线程名
     */
    String EVICT_THREAD_NAME = "ds-evict";

    /**
     * aes-key 配置键（约定仅经环境变量注入）
     */
    String AES_KEY_PROPERTY = "micro-ds.aes-key";

    /**
     * 环境变量来源的 property source 名称（包装源沿用 delegate 名称）
     */
    String SYSTEM_ENVIRONMENT_SOURCE = "systemEnvironment";

    /**
     * Boot 附加的 configurationProperties 适配源名称（合成属性源视图，非实际来源，检测时跳过）
     */
    String CONFIGURATION_PROPERTIES_SOURCE = "configurationProperties";

    /**
     * context-propagation 注册 key（路由栈跨线程传递，与 sh.identity 同机制）
     */
    String CONTEXT_PROPAGATION_KEY = "sh.datasource";

}
