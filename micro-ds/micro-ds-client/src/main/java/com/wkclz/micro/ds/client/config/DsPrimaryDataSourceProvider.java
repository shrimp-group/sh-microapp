package com.wkclz.micro.ds.client.config;

import com.baomidou.dynamic.datasource.provider.DynamicDataSourceProvider;
import com.baomidou.dynamic.datasource.spring.boot.autoconfigure.DynamicDataSourceProperties;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.Map;

/**
 * 将主库 DataSource bean（spring.datasource.*）注册为路由的 primary 数据源，动态数据源一律运行期加入
 */
@Slf4j
@Component
public class DsPrimaryDataSourceProvider implements DynamicDataSourceProvider {

    /**
     * 按名注入主库：容器内另有 @Primary 路由数据源，按类型注入会命中路由自身
     */
    @Resource(name = "dataSource")
    private DataSource dataSource;
    @Resource
    private DynamicDataSourceProperties properties;

    @Override
    public Map<String, DataSource> loadDataSources() {
        String primaryKey = properties.getPrimary();
        log.info("ds primary datasource registered, key: {}", primaryKey);
        return Map.of(primaryKey, dataSource);
    }

}
