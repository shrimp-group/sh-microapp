package com.wkclz.micro.dbview.service;

import com.wkclz.micro.ds.client.api.DsApi;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

@Service
public class DbviewConnectionService {

    private static final Logger log = LoggerFactory.getLogger(DbviewConnectionService.class);

    @Resource
    private DsApi dsApi;
    @Resource
    private DataSource dataSource;

    /**
     * 统一目标库执行入口：经 DsApi 路由到指定数据源，在路由作用域内获取连接执行，异常统一包装
     */
    public <T> T execute(String dsCode, ThrowingFunction<Connection, T> action) {
        log.info("dbview 目标库执行, dsCode={}", dsCode);
        return dsApi.use(dsCode, () -> {
            try (Connection conn = dataSource.getConnection()) {
                return action.apply(conn);
            } catch (SQLException e) {
                log.error("数据库操作失败, dsCode: {}", dsCode, e);
                throw new RuntimeException("数据库操作失败: " + e.getMessage(), e);
            }
        });
    }

    /**
     * 目标库操作回调，允许抛出 SQLException
     */
    @FunctionalInterface
    public interface ThrowingFunction<T, R> {
        R apply(T t) throws SQLException;
    }
}
