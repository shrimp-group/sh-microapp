package com.wkclz.micro.form.cache;

import com.wkclz.micro.form.bean.dto.MdmFormDto;
import com.wkclz.micro.form.bean.entity.MdmFormItem;
import com.wkclz.micro.form.mapper.MdmFormItemMapper;
import com.wkclz.micro.form.mapper.MdmFormMapper;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * FormCache 单元测试：本地缓存 + Redis 时间戳双写的刷新/跳过/初始化分支
 * 缓存静态字段在每个用例前后重置，避免用例间污染
 */
@ExtendWith(MockitoExtension.class)
class FormCacheTest {

    @Mock
    private MdmFormMapper mdmFormMapper;
    @Mock
    private MdmFormItemMapper mdmFormItemMapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private BoundValueOperations<String, String> boundValueOps;

    private FormCache formCache;

    @BeforeEach
    void setUp() {
        formCache = new FormCache();
        ReflectionTestUtils.setField(formCache, "mdmFormMapper", mdmFormMapper);
        ReflectionTestUtils.setField(formCache, "mdmFormItemMapper", mdmFormItemMapper);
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

    private MdmFormDto form(String formCode) {
        MdmFormDto dto = new MdmFormDto();
        dto.setFormCode(formCode);
        return dto;
    }

    @Test
    void getFormShouldReturnNullForBlankCode() {
        assertNull(formCache.getForm(""));
        assertNull(formCache.getForm(" "));
    }

    @Test
    void getFormShouldReturnNullWhenFormAbsent() {
        when(mdmFormMapper.getForm4Cache()).thenReturn(List.of());
        assertNull(formCache.getForm("F404"));
    }

    @Test
    void getFormShouldLoadItemsOnInit() {
        MdmFormItem item = new MdmFormItem();
        item.setFormCode("F1");
        item.setItemName("userName");
        when(mdmFormMapper.getForm4Cache()).thenReturn(List.of(form("F1"), form("F2")));
        when(mdmFormItemMapper.getFormItem4Cache()).thenReturn(List.of(item));

        MdmFormDto loaded = formCache.getForm("F1");
        assertNotNull(loaded);
        assertEquals(1, loaded.getItems().size());
        // F2 无输入项
        assertNull(formCache.getForm("F2").getItems());
        assertNull(formCache.getForm("F404"));
    }

    @Test
    void getFormShouldHitLocalCacheWithoutDb() {
        MdmFormDto cached = form("F1");
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", cached));

        assertSame(cached, formCache.getForm("F1"));
        verify(mdmFormMapper, org.mockito.Mockito.never()).getForm4Cache();
    }

    @Test
    void clearCacheShouldWriteRedisFlagAndReinit() {
        mockRedisOps();
        when(mdmFormMapper.getForm4Cache()).thenReturn(List.of());

        formCache.clearCache();

        verify(boundValueOps).set(anyString());
        verify(boundValueOps).expire(1, TimeUnit.MINUTES);
        assertNotNull(ReflectionTestUtils.getField(FormCache.class, "CACHE_TIME"));
    }

    @Test
    void autoReflashShouldInitWhenLocalCacheEmpty() {
        when(mdmFormMapper.getForm4Cache()).thenReturn(List.of());

        formCache.autoReflash();

        assertNotNull(ReflectionTestUtils.getField(FormCache.class, "CACHE_FORM"));
    }

    @Test
    void autoReflashShouldSkipWhenRedisFlagAbsent() {
        mockRedisOps();
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", form("F1")));
        ReflectionTestUtils.setField(FormCache.class, "CACHE_TIME", System.currentTimeMillis());
        when(boundValueOps.get()).thenReturn(null);

        formCache.autoReflash();

        verify(mdmFormMapper, org.mockito.Mockito.never()).getForm4Cache();
    }

    @Test
    void autoReflashShouldSkipWhenLocalCacheNewer() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", form("F1")));
        ReflectionTestUtils.setField(FormCache.class, "CACHE_TIME", now + 2_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now));

        formCache.autoReflash();

        verify(mdmFormMapper, org.mockito.Mockito.never()).getForm4Cache();
    }

    @Test
    void autoReflashShouldSkipWhenFlagExpired() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        // 本地缓存与 redis 标记同为过期时间：通过"本地更新"检查后命中"超过 1 分钟"跳过分支
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", form("F1")));
        ReflectionTestUtils.setField(FormCache.class, "CACHE_TIME", now - 61_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now - 61_000));

        formCache.autoReflash();

        verify(mdmFormMapper, org.mockito.Mockito.never()).getForm4Cache();
    }

    @Test
    void autoReflashShouldSkipInitByFiveSecondGuard() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", form("F1")));
        ReflectionTestUtils.setField(FormCache.class, "CACHE_TIME", now - 100);
        when(boundValueOps.get()).thenReturn(String.valueOf(now));

        formCache.autoReflash();

        verify(mdmFormMapper, org.mockito.Mockito.never()).getForm4Cache();
    }

    @Test
    void autoReflashShouldFullReloadWhenGuardExpired() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(FormCache.class, "CACHE_FORM", Map.of("F1", form("F1")));
        ReflectionTestUtils.setField(FormCache.class, "CACHE_TIME", now - 6_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now - 200));
        when(mdmFormMapper.getForm4Cache()).thenReturn(List.of(form("F2")));
        when(mdmFormItemMapper.getFormItem4Cache()).thenReturn(List.of());

        formCache.autoReflash();

        MdmFormDto refreshed = (MdmFormDto) ((Map<?, ?>) ReflectionTestUtils.getField(FormCache.class, "CACHE_FORM")).get("F2");
        assertNotNull(refreshed);
    }

}
