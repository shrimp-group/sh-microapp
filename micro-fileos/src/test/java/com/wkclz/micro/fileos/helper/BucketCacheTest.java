package com.wkclz.micro.fileos.helper;

import com.wkclz.micro.fileos.bean.entity.MdmFileosBucket;
import com.wkclz.micro.fileos.mapper.MdmFileosBucketMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Bucket 缓存测试（Redis Pub/Sub 两级缓存，静态缓存字段逐测试重置）
 */
@ExtendWith(MockitoExtension.class)
class BucketCacheTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private MdmFileosBucketMapper mdmFileosBucketMapper;

    @Mock
    private RedisMessageListenerContainer redisMessageListenerContainer;

    @InjectMocks
    private BucketCache bucketCache;

    @BeforeEach
    @AfterEach
    void resetStaticCache() throws Exception {
        setStatic("CACHE_BUCKET", null);
        setStatic("CACHE_BUCKET_DEFAULT", null);
        setStatic("CACHE_TIME", 0L);
    }

    private static void setStatic(String name, Object value) throws Exception {
        Field field = BucketCache.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    private MdmFileosBucket bucket(String name, Integer defaultFlag) {
        MdmFileosBucket bucket = new MdmFileosBucket();
        bucket.setBucketName(name);
        bucket.setDefaultFlag(defaultFlag);
        return bucket;
    }

    @Test
    void initShouldRegisterListenerAndLoadCache() {
        when(mdmFileosBucketMapper.selectByEntity(any(MdmFileosBucket.class)))
            .thenReturn(List.of(bucket("b1", 1)));
        bucketCache.init();
        verify(redisMessageListenerContainer).addMessageListener(
            any(org.springframework.data.redis.connection.MessageListener.class),
            any(org.springframework.data.redis.listener.ChannelTopic.class));
        assertNotNull(bucketCache.get());
    }

    @Test
    void onMessageShouldReloadCache() {
        when(mdmFileosBucketMapper.selectByEntity(any(MdmFileosBucket.class)))
            .thenReturn(List.of(bucket("b1", 1)));
        bucketCache.onMessage(null, null);
        assertEquals("b1", bucketCache.get().getBucketName());
    }

    @Test
    void clearCacheShouldPublishAndReload() {
        when(mdmFileosBucketMapper.selectByEntity(any(MdmFileosBucket.class)))
            .thenReturn(List.of(bucket("b1", 1)));
        bucketCache.clearCache();
        verify(stringRedisTemplate).convertAndSend(anyString(), anyString());
        assertEquals("b1", bucketCache.get().getBucketName());
    }

    @Test
    void getShouldReturnNullWhenNoBucketAtAll() {
        when(mdmFileosBucketMapper.selectByEntity(any(MdmFileosBucket.class)))
            .thenReturn(List.of());
        assertNull(bucketCache.get());
    }

    @Test
    void getShouldFallBackToFirstBucketWhenNoDefaultFlag() {
        when(mdmFileosBucketMapper.selectByEntity(any(MdmFileosBucket.class)))
            .thenReturn(List.of(bucket("b1", 0), bucket("b2", 0)));
        assertEquals("b1", bucketCache.get().getBucketName());
        assertEquals("b2", bucketCache.get("b2").getBucketName());
    }

    @Test
    void getShouldReturnNullWhenDefaultBucketNameNull() {
        // 空列表分支：CACHE_BUCKET_DEFAULT 为空 bucketName
        when(mdmFileosBucketMapper.selectByEntity(any(MdmFileosBucket.class)))
            .thenReturn(List.of());
        bucketCache.get("any");
        assertNull(bucketCache.get());
    }

    @Test
    void getByNameShouldReturnNullOnBlankOrMissing() {
        assertNull(bucketCache.get(null));
        assertNull(bucketCache.get(" "));
        assertNull(bucketCache.get("missing"));
    }

    @Test
    void getByNameShouldReturnConfiguredBucket() {
        when(mdmFileosBucketMapper.selectByEntity(any(MdmFileosBucket.class)))
            .thenReturn(List.of(bucket("b1", 1)));
        assertEquals("b1", bucketCache.get("b1").getBucketName());
        assertNull(bucketCache.get("missing"));
    }

    @Test
    void loadCacheShouldDebounceWithinThreeSeconds() {
        doAnswer(inv -> List.of(bucket("b1", 1)))
            .when(mdmFileosBucketMapper).selectByEntity(any(MdmFileosBucket.class));
        // 首次加载进缓存
        bucketCache.get();
        // 3 秒防抖窗口内再次触发不应重复查库
        bucketCache.get();
        verify(mdmFileosBucketMapper, org.mockito.Mockito.times(1)).selectByEntity(any(MdmFileosBucket.class));
    }

    @Test
    void cacheMapShouldContainAllBucketsAfterLoad() {
        when(mdmFileosBucketMapper.selectByEntity(any(MdmFileosBucket.class)))
            .thenReturn(List.of(bucket("b1", 0), bucket("b2", 1)));
        bucketCache.get();
        assertEquals("b2", bucketCache.get().getBucketName());
        Map<String, MdmFileosBucket> cache = bucketCache.get("b1") != null ? Map.of("b1", bucketCache.get("b1")) : Map.of();
        assertEquals(1, cache.size());
    }

    @Test
    void getShouldReturnNullWhenDebouncedWithNullDefaultBucket() throws Exception {
        // 缓存 Map 非空且在 3 秒防抖窗口内、默认 bucket 为 null → loadCache 提前返回
        MdmFileosBucket b1 = bucket("b1", 0);
        setStatic("CACHE_BUCKET", Map.of("b1", b1));
        setStatic("CACHE_TIME", System.currentTimeMillis());
        setStatic("CACHE_BUCKET_DEFAULT", null);

        assertNull(bucketCache.get());
        // 命中防抖，未重新查库
        verify(mdmFileosBucketMapper, org.mockito.Mockito.never()).selectByEntity(any(MdmFileosBucket.class));
    }

    @Test
    void getShouldLoadCacheWhenCacheMapEmptyAndTimeFresh() throws Exception {
        // 缓存 Map 为空（即使时间新鲜）→ 触发全量加载
        setStatic("CACHE_BUCKET", null);
        setStatic("CACHE_TIME", System.currentTimeMillis());
        setStatic("CACHE_BUCKET_DEFAULT", null);
        when(mdmFileosBucketMapper.selectByEntity(any(MdmFileosBucket.class)))
            .thenReturn(List.of(bucket("b1", 1)));

        assertEquals("b1", bucketCache.get("b1").getBucketName());
    }

}
