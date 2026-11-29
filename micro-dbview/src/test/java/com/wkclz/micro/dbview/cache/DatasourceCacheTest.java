package com.wkclz.micro.dbview.cache;

import com.wkclz.micro.dbview.bean.entity.DbviewDatasource;
import com.wkclz.micro.dbview.mapper.DbviewDatasourceMapper;
import com.wkclz.redis.helper.RedisHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据源缓存单元测试：命中/未命中回源/空值不缓存/失效
 */
@ExtendWith(MockitoExtension.class)
class DatasourceCacheTest {

    @Mock
    private RedisHelper redisHelper;

    @Mock
    private DbviewDatasourceMapper datasourceMapper;

    private DatasourceCache cache;

    @BeforeEach
    void setUp() {
        cache = new DatasourceCache();
        ReflectionTestUtils.setField(cache, "redisHelper", redisHelper);
        ReflectionTestUtils.setField(cache, "datasourceMapper", datasourceMapper);
    }

    @Test
    void getDatasourceShouldReturnCachedValue() {
        DbviewDatasource cached = new DbviewDatasource();
        cached.setId(1L);
        when(redisHelper.get("dbview:datasource:1")).thenReturn(cached);

        assertSame(cached, cache.getDatasource(1L));
        verify(datasourceMapper, never()).selectById(1L);
    }

    @Test
    void getDatasourceShouldLoadAndCacheWhenMissed() {
        DbviewDatasource ds = new DbviewDatasource();
        ds.setId(2L);
        when(redisHelper.get("dbview:datasource:2")).thenReturn(null);
        when(datasourceMapper.selectById(2L)).thenReturn(ds);

        assertSame(ds, cache.getDatasource(2L));
        verify(redisHelper).set(eq("dbview:datasource:2"), eq(ds), eq(300L), eq(TimeUnit.SECONDS));
    }

    @Test
    void getDatasourceShouldNotCacheWhenEntityAbsent() {
        when(redisHelper.get(anyString())).thenReturn(null);
        when(datasourceMapper.selectById(3L)).thenReturn(null);

        assertNull(cache.getDatasource(3L));
        verify(redisHelper, never()).set(anyString(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyLong(),
            org.mockito.ArgumentMatchers.any());
    }

    @Test
    void evictShouldDeleteCacheKey() {
        cache.evict(4L);
        verify(redisHelper).delete("dbview:datasource:4");
    }
}
