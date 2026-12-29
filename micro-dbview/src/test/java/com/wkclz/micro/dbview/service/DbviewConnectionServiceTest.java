package com.wkclz.micro.dbview.service;

import com.wkclz.micro.ds.client.api.DsApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 连接服务单元测试（mock DsApi + DataSource，不连真库）。
 * DsApi.use 直接执行传入 Supplier，连接经 mock DataSource 获取。
 * 覆盖：结果透传与连接使用、获取连接失败包装、action 抛 SQLException 包装
 */
@ExtendWith(MockitoExtension.class)
class DbviewConnectionServiceTest {

    @Mock
    private DsApi dsApi;

    @Mock
    private DataSource dataSource;

    private DbviewConnectionService service;

    @BeforeEach
    void setUp() {
        service = new DbviewConnectionService();
        ReflectionTestUtils.setField(service, "dsApi", dsApi);
        ReflectionTestUtils.setField(service, "dataSource", dataSource);
    }

    /** DsApi.use 直接执行传入 Supplier，模拟路由作用域内同步执行 */
    private void stubUseRunsSupplier() {
        when(dsApi.use(ArgumentMatchers.anyString(), ArgumentMatchers.<Supplier<Object>>any()))
            .thenAnswer(inv -> ((Supplier<Object>) inv.getArgument(1)).get());
    }

    @Test
    void executeShouldRouteByDsCodeAndPassthroughResult() throws SQLException {
        stubUseRunsSupplier();
        Connection conn = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(conn);

        String result = service.execute("ds_x", c -> "ok");

        assertEquals("ok", result);
        verify(dsApi).use(eq("ds_x"), ArgumentMatchers.<Supplier<Object>>any());
        verify(dataSource).getConnection();
        verify(conn).close();
    }

    @Test
    void executeShouldWrapWhenGetConnectionFails() throws SQLException {
        stubUseRunsSupplier();
        when(dataSource.getConnection()).thenThrow(new SQLException("pool broken"));

        RuntimeException ex = assertThrows(RuntimeException.class,
            () -> service.execute("ds_x", c -> "never"));
        assertTrue(ex.getMessage().contains("数据库操作失败"));
        assertEquals("pool broken", ex.getCause().getMessage());
    }

    @Test
    void executeShouldWrapWhenActionThrowsSQLException() throws SQLException {
        stubUseRunsSupplier();
        Connection conn = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(conn);

        RuntimeException ex = assertThrows(RuntimeException.class,
            () -> service.execute("ds_x", c -> {
                throw new SQLException("query broken");
            }));
        assertTrue(ex.getMessage().contains("数据库操作失败"));
        assertEquals("query broken", ex.getCause().getMessage());
        verify(conn).close();
    }
}
