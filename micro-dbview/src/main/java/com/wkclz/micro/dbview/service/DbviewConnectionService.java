package com.wkclz.micro.dbview.service;

import com.wkclz.micro.dbview.bean.entity.DbviewDatasource;
import com.wkclz.micro.dbview.config.DbviewConfig;
import com.wkclz.micro.dbview.mapper.DbviewDatasourceMapper;
import com.wkclz.mybatis.bean.DataSourceInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

@Service
public class DbviewConnectionService {

    private static final Logger log = LoggerFactory.getLogger(DbviewConnectionService.class);

    @Autowired
    private DbviewDatasourceMapper datasourceMapper;

    @Autowired
    private DbviewConfig dbviewConfig;

    public <T> T executeOnDatasource(Long datasourceId, Supplier<T> action) {
        return CompletableFuture.supplyAsync(() -> action.get()).join();
    }

    public boolean testConnection(Long datasourceId) {
        log.info("数据源连接测试, datasourceId={}", datasourceId);
        DbviewDatasource ds = datasourceMapper.selectById(datasourceId);
        if (ds == null) {
            return false;
        }
        String password = decryptPassword(ds.getPassword());
        DataSourceInfo info = new DataSourceInfo();
        info.setUrl(ds.getJdbcUrl());
        info.setUsername(ds.getUsername());
        info.setPassword(password);
        try {
            Connection conn = DataSourceInfo.getConnect(info);
            if (conn != null) {
                conn.close();
                return true;
            }
        } catch (SQLException e) {
            log.warn("测试数据源连接失败: datasourceId={}, error={}", datasourceId, e.getMessage());
        }
        return false;
    }

    public boolean testConnection(DbviewDatasource ds) {
        log.info("数据源连接测试, jdbcUrl={}", ds.getJdbcUrl());
        String password = decryptPassword(ds.getPassword());
        DataSourceInfo info = new DataSourceInfo();
        info.setUrl(ds.getJdbcUrl());
        info.setUsername(ds.getUsername());
        info.setPassword(password);
        try {
            Connection conn = DataSourceInfo.getConnect(info);
            if (conn != null) {
                conn.close();
                return true;
            }
        } catch (SQLException e) {
            log.warn("测试数据源连接失败: {}", e.getMessage());
        }
        return false;
    }

    public String encryptPassword(String password) {
        String aesKey = dbviewConfig.getAesKey();
        if (aesKey == null || aesKey.isBlank()) {
            return password;
        }
        return password;
    }

    public String decryptPassword(String encryptedPassword) {
        String aesKey = dbviewConfig.getAesKey();
        if (aesKey == null || aesKey.isBlank()) {
            return encryptedPassword;
        }
        return encryptedPassword;
    }
}
