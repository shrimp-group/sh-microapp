package com.wkclz.micro.form.cache;

import com.wkclz.micro.form.bean.dto.FormCacheDto;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.micro.form.mapper.FormFieldMapper;
import com.wkclz.micro.form.mapper.FormInfoMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.BoundValueOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * FormCache 单元测试：本地缓存（formCode → PUBLISHED 版本 + 字段集快照）+ Redis 时间戳双写的刷新/跳过/初始化分支。
 * 缓存静态字段在每个用例前后重置，避免用例间污染
 */
@ExtendWith(MockitoExtension.class)
class FormCacheTest {

    @Mock
    private FormInfoMapper formInfoMapper;
    @Mock
    private FormFieldMapper formFieldMapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private BoundValueOperations<String, String> boundValueOps;

    private FormCache formCache;

    @BeforeEach
    void setUp() {
        formCache = new FormCache();
        ReflectionTestUtils.setField(formCache, "formInfoMapper", formInfoMapper);
        ReflectionTestUtils.setField(formCache, "formFieldMapper", formFieldMapper);
        ReflectionTestUtils.setField(formCache, "stringRedisTemplate", stringRedisTemplate);
        resetStaticCache();
    }

    @AfterEach
    void tearDown() {
        resetStaticCache();
    }

    private static void resetStaticCache() {
        ReflectionTestUtils.setField(FormCache.class, "CACHE_TIME", null);
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", null);
    }

    private void mockRedisOps() {
        when(stringRedisTemplate.boundValueOps(anyString())).thenReturn(boundValueOps);
    }

    private FormVersion publishedVersion(String formCode, int formVersion) {
        FormVersion version = new FormVersion();
        version.setFormCode(formCode);
        version.setFormVersion(formVersion);
        return version;
    }

    private FormField field(String formCode, String fieldCode) {
        FormField field = new FormField();
        field.setFormCode(formCode);
        field.setFieldCode(fieldCode);
        return field;
    }

    @Test
    void getPublishedFormShouldReturnNullForBlankCode() {
        assertNull(formCache.getPublishedForm(""));
        assertNull(formCache.getPublishedForm(" "));
    }

    @Test
    void getPublishedFormShouldLoadOnInitAndGroupFields() {
        when(formInfoMapper.getPublished4Cache()).thenReturn(List.of(
                publishedVersion("F1", 2),
                publishedVersion("F2", 1)));
        when(formFieldMapper.getPublished4Cache()).thenReturn(List.of(field("F1", "userName")));

        FormCacheDto f1 = formCache.getPublishedForm("F1");

        assertNotNull(f1);
        assertEquals(2, f1.getVersion());
        assertEquals(1, f1.getFields().size());
        // F2 无字段
        assertNull(formCache.getPublishedForm("F2").getFields());
        assertNull(formCache.getPublishedForm("F404"));
    }

    @Test
    void getPublishedFormShouldReturnEmptyMapWhenNoPublishedForm() {
        when(formInfoMapper.getPublished4Cache()).thenReturn(List.of());

        assertNull(formCache.getPublishedForm("F1"));
        assertNotNull(ReflectionTestUtils.getField(FormCache.class, "CACHE_FORM"));
    }

    @Test
    void getPublishedFormShouldHitLocalCacheWithoutDb() {
        FormCacheDto cached = new FormCacheDto();
        cached.setVersion(1);
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", cached));

        assertSame(cached, formCache.getPublishedForm("F1"));
        verify(formInfoMapper, never()).getPublished4Cache();
    }

    @Test
    void clearCacheShouldWriteRedisFlagAndReinit() {
        mockRedisOps();
        when(formInfoMapper.getPublished4Cache()).thenReturn(List.of());

        formCache.clearCache();

        verify(boundValueOps).set(anyString());
        verify(boundValueOps).expire(1, TimeUnit.MINUTES);
        assertNotNull(ReflectionTestUtils.getField(FormCache.class, "CACHE_TIME"));
    }

    @Test
    void autoReflashShouldInitWhenLocalCacheEmpty() {
        when(formInfoMapper.getPublished4Cache()).thenReturn(List.of());

        formCache.autoReflash();

        assertNotNull(ReflectionTestUtils.getField(FormCache.class, "CACHE_FORM"));
    }

    @Test
    void autoReflashShouldSkipWhenRedisFlagAbsent() {
        mockRedisOps();
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", new FormCacheDto()));
        ReflectionTestUtils.setField(FormCache.class, "CACHE_TIME", System.currentTimeMillis());
        when(boundValueOps.get()).thenReturn(null);

        formCache.autoReflash();

        verify(formInfoMapper, never()).getPublished4Cache();
    }

    @Test
    void autoReflashShouldSkipWhenLocalCacheNewer() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", new FormCacheDto()));
        ReflectionTestUtils.setField(FormCache.class, "CACHE_TIME", now + 2_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now));

        formCache.autoReflash();

        verify(formInfoMapper, never()).getPublished4Cache();
    }

    @Test
    void autoReflashShouldSkipWhenFlagExpired() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        // 本地缓存与 redis 标记同为过期时间：通过"本地更新"检查后命中"超过 1 分钟"跳过分支
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", new FormCacheDto()));
        ReflectionTestUtils.setField(FormCache.class, "CACHE_TIME", now - 61_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now - 61_000));

        formCache.autoReflash();

        verify(formInfoMapper, never()).getPublished4Cache();
    }

    @Test
    void autoReflashShouldSkipInitByFiveSecondGuard() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", new FormCacheDto()));
        ReflectionTestUtils.setField(FormCache.class, "CACHE_TIME", now - 100);
        when(boundValueOps.get()).thenReturn(String.valueOf(now));

        formCache.autoReflash();

        verify(formInfoMapper, never()).getPublished4Cache();
    }

    @Test
    void autoReflashShouldFullReloadWhenGuardExpired() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", new FormCacheDto()));
        ReflectionTestUtils.setField(FormCache.class, "CACHE_TIME", now - 6_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now - 200));
        when(formInfoMapper.getPublished4Cache()).thenReturn(List.of(publishedVersion("F2", 3)));
        when(formFieldMapper.getPublished4Cache()).thenReturn(List.of());

        formCache.autoReflash();

        FormCacheDto refreshed = ((Map<String, FormCacheDto>) ReflectionTestUtils.getField(FormCache.class, "CACHE_FORM")).get("F2");
        assertNotNull(refreshed);
        assertEquals(3, refreshed.getVersion());
    }

}
