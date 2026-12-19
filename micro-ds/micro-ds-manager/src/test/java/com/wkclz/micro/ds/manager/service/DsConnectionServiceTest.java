package com.wkclz.micro.ds.manager.service;

import com.alibaba.druid.pool.DruidDataSource;
import com.alibaba.druid.pool.DruidPooledConnection;
import com.wkclz.micro.ds.client.bean.dto.DsParam;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.helper.DsPasswordHelper;
import com.wkclz.micro.ds.manager.bean.req.DsSourceTestReq;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceTestResp;
import com.wkclz.micro.ds.manager.mapper.DsSourceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据源测试连接服务单元测试：临时池经包级钩子 createDataSource 替换为 mock，不建立真实连接
 */
@ExtendWith(MockitoExtension.class)
class DsConnectionServiceTest {

    @Mock
    private DruidPooledConnection connection;
    @Mock
    private DruidDataSource dataSource;
    @Mock
    private DsSourceMapper sourceMapper;
    @Mock
    private DsPasswordHelper passwordHelper;

    private DsConnectionService service;

    @BeforeEach
    void setUp() {
        service = spy(new DsConnectionService());
        ReflectionTestUtils.setField(service, "sourceMapper", sourceMapper);
        ReflectionTestUtils.setField(service, "passwordHelper", passwordHelper);
    }

    private DsSourceTestReq formReq() {
        DsSourceTestReq req = new DsSourceTestReq();
        req.setDbType("MYSQL");
        req.setHost("127.0.0.1");
        req.setPort(3306);
        req.setDatabaseName("order");
        req.setUsername("root");
        req.setPassword("pwd");
        req.setReadonly(0);
        return req;
    }

    private DsSource stored() {
        DsSource ds = new DsSource();
        ds.setId(1L);
        ds.setDsCode("order_db");
        ds.setDbType("MYSQL");
        ds.setHost("stored-host");
        ds.setPort(3306);
        ds.setDatabaseName("order");
        ds.setUsername("root");
        ds.setPassword("ENC(stored)");
        ds.setConnectParams("[{\"key\":\"useSSL\",\"value\":\"false\"}]");
        ds.setReadonly(0);
        return ds;
    }

    @Test
    void testShouldSucceedWithFormOnly() throws SQLException {
        // 未保存表单：直接使用表单密码，连接后关闭连接与临时池
        doReturn(dataSource).when(service).createDataSource(any(DsSource.class));
        when(dataSource.getConnection()).thenReturn(connection);

        DsSourceTestResp resp = service.test(formReq());

        assertTrue(resp.getSuccess());
        assertEquals("连接成功", resp.getMessage());
        assertTrue(resp.getCostMs() >= 0);
        ArgumentCaptor<DsSource> captor = ArgumentCaptor.forClass(DsSource.class);
        verify(service).createDataSource(captor.capture());
        assertEquals("pwd", captor.getValue().getPassword());
        assertEquals("[]", captor.getValue().getConnectParams());
        verify(connection).close();
        verify(dataSource).close();
        verify(sourceMapper, never()).selectById(any());
    }

    @Test
    void testShouldUseStoredConfigWhenOnlyIdGiven() throws SQLException {
        // 仅传 id：取已保存配置，密码解密后使用
        doReturn(dataSource).when(service).createDataSource(any(DsSource.class));
        when(dataSource.getConnection()).thenReturn(connection);
        when(sourceMapper.selectById(1L)).thenReturn(stored());
        when(passwordHelper.decrypt("ENC(stored)")).thenReturn("stored");

        DsSourceTestReq req = new DsSourceTestReq();
        req.setId(1L);
        DsSourceTestResp resp = service.test(req);

        assertTrue(resp.getSuccess());
        ArgumentCaptor<DsSource> captor = ArgumentCaptor.forClass(DsSource.class);
        verify(service).createDataSource(captor.capture());
        assertEquals("stored", captor.getValue().getPassword());
        assertEquals("stored-host", captor.getValue().getHost());
        assertEquals("[{\"key\":\"useSSL\",\"value\":\"false\"}]", captor.getValue().getConnectParams());
    }

    @Test
    void testShouldOverlayFormOnStoredConfig() throws SQLException {
        // 传 id 且表单含密码/主机/参数：表单覆盖已保存配置，密码直接使用不解密
        doReturn(dataSource).when(service).createDataSource(any(DsSource.class));
        when(dataSource.getConnection()).thenReturn(connection);
        when(sourceMapper.selectById(1L)).thenReturn(stored());

        DsSourceTestReq req = new DsSourceTestReq();
        req.setId(1L);
        req.setHost("new-host");
        req.setPassword("new");
        req.setConnectParams(List.of(new DsParam("serverTimezone", "Asia/Shanghai")));
        service.test(req);

        ArgumentCaptor<DsSource> captor = ArgumentCaptor.forClass(DsSource.class);
        verify(service).createDataSource(captor.capture());
        assertEquals("new", captor.getValue().getPassword());
        assertEquals("new-host", captor.getValue().getHost());
        assertEquals("order", captor.getValue().getDatabaseName());
        assertEquals("[{\"key\":\"serverTimezone\",\"value\":\"Asia/Shanghai\"}]", captor.getValue().getConnectParams());
        verify(passwordHelper, never()).decrypt(any());
    }

    @Test
    void testShouldReturnFailureWhenConnectionRefused() throws SQLException {
        // 连接失败：success=false 并返回原因，临时池仍关闭
        doReturn(dataSource).when(service).createDataSource(any(DsSource.class));
        when(dataSource.getConnection()).thenThrow(new SQLException("Connection refused"));

        DsSourceTestResp resp = service.test(formReq());

        assertFalse(resp.getSuccess());
        assertEquals("Connection refused", resp.getMessage());
        verify(connection, never()).close();
        verify(dataSource).close();
    }

    @Test
    void testShouldReturnFailureWhenParamsInvalid() {
        // 连接参数重复：组 URL 失败，不建临时池
        DsSourceTestReq req = formReq();
        req.setConnectParams(List.of(new DsParam("a", "1"), new DsParam("a", "2")));

        DsSourceTestResp resp = service.test(req);

        assertFalse(resp.getSuccess());
        assertTrue(resp.getMessage().contains("连接参数重复"));
        verify(service, never()).createDataSource(any(DsSource.class));
    }

    @Test
    void testShouldReturnFailureWhenStoredSourceMissing() {
        // 传 id 但记录不存在：返回失败原因
        when(sourceMapper.selectById(9L)).thenReturn(null);

        DsSourceTestReq req = new DsSourceTestReq();
        req.setId(9L);
        DsSourceTestResp resp = service.test(req);

        assertFalse(resp.getSuccess());
        assertEquals("数据源不存在", resp.getMessage());
        verify(service, never()).createDataSource(any(DsSource.class));
    }

    @Test
    void createDataSourceShouldBuildTemporaryPool() {
        // 临时池：URL/驱动按 client 规则组装，超时 5s，初始/最小/最大连接 1
        DsSource ds = stored();
        ds.setPassword("plain");

        DruidDataSource result = service.createDataSource(ds);

        assertEquals("jdbc:mysql://stored-host:3306/order?useSSL=false", result.getUrl());
        assertEquals("com.mysql.cj.jdbc.Driver", result.getDriverClassName());
        assertEquals("root", result.getUsername());
        assertEquals("plain", result.getPassword());
        assertEquals(1, result.getInitialSize());
        assertEquals(1, result.getMinIdle());
        assertEquals(1, result.getMaxActive());
        assertEquals(5000, result.getConnectTimeout());
        assertEquals(5000, result.getSocketTimeout());
    }

}
