package com.wkclz.micro.dbview.service;

import com.alibaba.druid.pool.DruidPooledConnection;
import com.wkclz.micro.dbview.bean.entity.DbviewDatasource;
import com.wkclz.micro.dbview.config.DbviewConfig;
import com.wkclz.micro.dbview.mapper.DbviewDatasourceMapper;
import com.wkclz.mybatis.bean.DataSourceInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.SQLException;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 连接服务单元测试（mockStatic DataSourceInfo/SpringContextHolder，不连真库）
 * 覆盖：数据源上下文执行、连接测试（实体缺失/成功/失败/null 连接）、密码透传
 */
@ExtendWith(MockitoExtension.class)
class DbviewConnectionServiceTest {

    @Mock
    private DbviewDatasourceMapper datasourceMapper;

    @Mock
    private DbviewConfig dbviewConfig;

    private DbviewConnectionService service;

    @BeforeEach
    void setUp() {
        service = new DbviewConnectionService();
        ReflectionTestUtils.setField(service, "datasourceMapper", datasourceMapper);
        ReflectionTestUtils.setField(service, "dbviewConfig", dbviewConfig);
    }

    @Test
    void executeOnDatasourceShouldReturnSupplierResult() {
        Supplier<String> supplier = () -> "ok";
        assertEquals("ok", service.executeOnDatasource(1L, supplier));
    }

    @Test
    void testConnectionByIdShouldReturnFalseWhenEntityAbsent() {
        when(datasourceMapper.selectById(1L)).thenReturn(null);
        assertFalse(service.testConnection(1L));
    }

    @Test
    void testConnectionByIdShouldReturnTrueWhenConnected() {
        DbviewDatasource ds = new DbviewDatasource();
        ds.setPassword("plain");
        when(datasourceMapper.selectById(1L)).thenReturn(ds);
        when(dbviewConfig.getAesKey()).thenReturn(null);
        DruidPooledConnection conn = mock(DruidPooledConnection.class);
        try (MockedStatic<DataSourceInfo> dsInfo = mockStatic(DataSourceInfo.class)) {
            dsInfo.when(() -> DataSourceInfo.getConnect(any(DataSourceInfo.class))).thenReturn(conn);
            assertTrue(service.testConnection(1L));
        }
    }

    @Test
    void testConnectionByIdShouldReturnFalseWhenCloseThrows() throws SQLException {
        DbviewDatasource ds = new DbviewDatasource();
        ds.setPassword("plain");
        when(datasourceMapper.selectById(2L)).thenReturn(ds);
        when(dbviewConfig.getAesKey()).thenReturn(null);
        DruidPooledConnection conn = mock(DruidPooledConnection.class);
        doThrow(new SQLException("close fail")).when(conn).close();
        try (MockedStatic<DataSourceInfo> dsInfo = mockStatic(DataSourceInfo.class)) {
            dsInfo.when(() -> DataSourceInfo.getConnect(any(DataSourceInfo.class))).thenReturn(conn);
            assertFalse(service.testConnection(2L));
        }
    }

    @Test
    void testConnectionByIdShouldReturnFalseWhenConnectNull() {
        DbviewDatasource ds = new DbviewDatasource();
        when(datasourceMapper.selectById(3L)).thenReturn(ds);
        when(dbviewConfig.getAesKey()).thenReturn(null);
        try (MockedStatic<DataSourceInfo> dsInfo = mockStatic(DataSourceInfo.class)) {
            dsInfo.when(() -> DataSourceInfo.getConnect(any(DataSourceInfo.class))).thenReturn(null);
            assertFalse(service.testConnection(3L));
        }
    }

    @Test
    void testConnectionByEntityShouldDecryptAndConnect() {
        DbviewDatasource ds = new DbviewDatasource();
        ds.setPassword("secret");
        when(dbviewConfig.getAesKey()).thenReturn("keykeykeykey");
        DruidPooledConnection conn = mock(DruidPooledConnection.class);
        try (MockedStatic<DataSourceInfo> dsInfo = mockStatic(DataSourceInfo.class)) {
            dsInfo.when(() -> DataSourceInfo.getConnect(any(DataSourceInfo.class))).thenReturn(conn);
            assertTrue(service.testConnection(ds));
        }
    }

    @Test
    void testConnectionByEntityShouldReturnFalseWhenConnectNull() {
        DbviewDatasource ds = new DbviewDatasource();
        when(dbviewConfig.getAesKey()).thenReturn(null);
        try (MockedStatic<DataSourceInfo> dsInfo = mockStatic(DataSourceInfo.class)) {
            dsInfo.when(() -> DataSourceInfo.getConnect(any(DataSourceInfo.class))).thenReturn(null);
            assertFalse(service.testConnection(ds));
        }
    }

    @Test
    void testConnectionByEntityShouldReturnFalseOnSQLException() throws SQLException {
        DbviewDatasource ds = new DbviewDatasource();
        when(dbviewConfig.getAesKey()).thenReturn(null);
        DruidPooledConnection conn = mock(DruidPooledConnection.class);
        doThrow(new SQLException("boom")).when(conn).close();
        try (MockedStatic<DataSourceInfo> dsInfo = mockStatic(DataSourceInfo.class)) {
            dsInfo.when(() -> DataSourceInfo.getConnect(any(DataSourceInfo.class))).thenReturn(conn);
            assertFalse(service.testConnection(ds));
        }
    }


    @Test
    void encryptPasswordShouldPassthroughWhenKeyMissing() {
        when(dbviewConfig.getAesKey()).thenReturn(null, "  ");
        assertEquals("plain", service.encryptPassword("plain"));
        assertEquals("plain2", service.encryptPassword("plain2"));
    }

    @Test
    void encryptDecryptShouldPassthroughWithAesKey() {
        when(dbviewConfig.getAesKey()).thenReturn("keykeykeykey");
        assertEquals("secret", service.encryptPassword("secret"));
        assertEquals("secret", service.decryptPassword("secret"));
    }

    @Test
    void decryptPasswordShouldPassthroughWhenKeyMissing() {
        when(dbviewConfig.getAesKey()).thenReturn(null);
        assertEquals("enc", service.decryptPassword("enc"));
        assertNull(service.decryptPassword(null));
    }
}
