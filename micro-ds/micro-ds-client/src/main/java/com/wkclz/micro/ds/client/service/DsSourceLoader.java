package com.wkclz.micro.ds.client.service;

import com.baomidou.dynamic.datasource.creator.DataSourceProperty;
import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;
import com.wkclz.core.exception.CommonException;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.bean.enums.DsStatusEnum;
import com.wkclz.micro.ds.client.bean.enums.DsTypeEnum;
import com.wkclz.micro.ds.client.helper.DsJdbcUrlHelper;
import com.wkclz.micro.ds.client.helper.DsPasswordHelper;
import com.wkclz.micro.ds.client.mapper.DsSourceReadMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Description: 数据源信息加载（client 对数据库仅具备读取 ds_source 的能力）
 * @author wangkaicun
 */
@Slf4j
@Component
public class DsSourceLoader {

    @Resource
    private DsPasswordHelper passwordHelper;
    @Resource
    private DsSourceReadMapper sourceReadMapper;

    /**
     * 按编码查主库；不存在或已停用抛 ValidationException，不建池
     */
    public DsSource load(String dsCode) {
        log.info("ds source load, code: {}", dsCode);
        try {
            DsSource ds = queryMain(() -> sourceReadMapper.selectByCode(dsCode));
            if (ds == null || !DsStatusEnum.ENABLE.getCode().equals(ds.getStatus())) {
                throw ValidationException.of("数据源[{}]不存在或已停用", dsCode);
            }
            return ds;
        } catch (CommonException e) {
            log.error("ds source load failed, code: {}", dsCode);
            throw e;
        }
    }

    /**
     * 启用中的数据源，按 sort 排序
     */
    public List<DsSource> loadEnabled() {
        log.info("ds source load enabled");
        return queryMain(sourceReadMapper::selectEnabled);
    }

    /**
     * 数据源定义转建池属性：poolName=编码，密码解密，URL 按连接参数组装，驱动按数据库类型
     */
    public DataSourceProperty toProperty(DsSource ds) {
        DataSourceProperty property = new DataSourceProperty();
        property.setPoolName(ds.getDsCode());
        property.setUrl(DsJdbcUrlHelper.buildUrl(ds));
        property.setUsername(ds.getUsername());
        property.setPassword(passwordHelper.decrypt(ds.getPassword()));
        property.setDriverClassName(DsTypeEnum.of(ds.getDbType()).getDriverClassName());
        return property;
    }

    /**
     * 查询主库：暂存并清空路由栈（嵌套切换时避免串库），查询后按原顺序恢复
     */
    private <T> T queryMain(Supplier<T> query) {
        List<String> held = new ArrayList<>();
        for (String key = DynamicDataSourceContextHolder.peek(); key != null; key = DynamicDataSourceContextHolder.peek()) {
            held.add(key);
            DynamicDataSourceContextHolder.poll();
        }
        try {
            return query.get();
        } finally {
            for (int i = held.size() - 1; i >= 0; i--) {
                DynamicDataSourceContextHolder.push(held.get(i));
            }
        }
    }

}
