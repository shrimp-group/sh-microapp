package com.wkclz.micro.dbview.config;

import com.wkclz.micro.dbview.bean.entity.DbviewDatasource;
import com.wkclz.micro.dbview.mapper.DbviewDatasourceMapper;
import com.wkclz.mybatis.bean.DataSourceInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

/**
 * 动态数据源工厂单元测试：key → datasourceId 装配、实体缺失返回 null
 */
@ExtendWith(MockitoExtension.class)
class DbviewDataSourceFactoryTest {

    @Mock
    private DbviewDatasourceMapper datasourceMapper;

    private DbviewDataSourceFactory factory;

    @BeforeEach
    void setUp() {
        factory = new DbviewDataSourceFactory();
        ReflectionTestUtils.setField(factory, "datasourceMapper", datasourceMapper);
    }

    @Test
    void createDataSourceShouldReturnNullWhenEntityAbsent() {
        when(datasourceMapper.selectById(9L)).thenReturn(null);
        assertNull(factory.createDataSource("9"));
    }

    @Test
    void createDataSourceShouldAssembleInfoFromEntity() {
        DbviewDatasource ds = new DbviewDatasource();
        ds.setId(1L);
        ds.setJdbcUrl("jdbc:mysql://127.0.0.1:3306/db1");
        ds.setUsername("root");
        ds.setPassword("enc");
        when(datasourceMapper.selectById(1L)).thenReturn(ds);

        DataSourceInfo info = factory.createDataSource("1");
        assertEquals("jdbc:mysql://127.0.0.1:3306/db1", info.getUrl());
        assertEquals("root", info.getUsername());
        assertEquals("enc", info.getPassword());
    }
}
