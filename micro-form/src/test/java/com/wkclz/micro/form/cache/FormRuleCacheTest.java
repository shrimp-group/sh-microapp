package com.wkclz.micro.form.cache;

import com.wkclz.micro.form.bean.dto.MdmFormRuleDto;
import com.wkclz.micro.form.bean.dto.MdmFormRuleFieldDto;
import com.wkclz.micro.form.bean.dto.MdmFormRuleFieldValidatorDto;
import com.wkclz.micro.form.mapper.MdmFormRuleFieldMapper;
import com.wkclz.micro.form.mapper.MdmFormRuleFieldValidatorMapper;
import com.wkclz.micro.form.mapper.MdmFormRuleMapper;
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
 * FormRuleCache 单元测试：method+uri 键构建、字段/验证器分组装载、Redis 时间戳轮询分支
 */
@ExtendWith(MockitoExtension.class)
class FormRuleCacheTest {

    @Mock
    private MdmFormRuleMapper mdmFormRuleMapper;
    @Mock
    private MdmFormRuleFieldMapper mdmFormRuleFieldMapper;
    @Mock
    private MdmFormRuleFieldValidatorMapper mdmFormRuleFieldValidatorMapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private BoundValueOperations<String, String> boundValueOps;

    private FormRuleCache formRuleCache;

    @BeforeEach
    void setUp() {
        formRuleCache = new FormRuleCache();
        ReflectionTestUtils.setField(formRuleCache, "mdmFormRuleMapper", mdmFormRuleMapper);
        ReflectionTestUtils.setField(formRuleCache, "mdmFormRuleFieldMapper", mdmFormRuleFieldMapper);
        ReflectionTestUtils.setField(formRuleCache, "mdmFormRuleFieldValidatorMapper", mdmFormRuleFieldValidatorMapper);
        ReflectionTestUtils.setField(formRuleCache, "stringRedisTemplate", stringRedisTemplate);
        resetStaticCache();
    }

    @AfterEach
    void tearDown() {
        resetStaticCache();
    }

    private static void resetStaticCache() {
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_TIME", null);
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_ITEM", null);
    }

    private void mockRedisOps() {
        when(stringRedisTemplate.boundValueOps(anyString())).thenReturn(boundValueOps);
    }

    private MdmFormRuleDto rule(String formRuleCode, String method, String uri) {
        MdmFormRuleDto dto = new MdmFormRuleDto();
        dto.setFormRuleCode(formRuleCode);
        dto.setApiMethod(method);
        dto.setApiUri(uri);
        return dto;
    }

    @Test
    void getFormRuleShouldReturnNullForBlankInput() {
        assertNull(formRuleCache.getFormRule(null, "/x"));
        assertNull(formRuleCache.getFormRule("POST", " "));
    }

    @Test
    void getFormRuleShouldInitAndGroupFieldsValidators() {
        when(mdmFormRuleMapper.get4Cache()).thenReturn(List.of(
                rule("R1", "POST", "/save"),
                rule("R2", "GET", "/query")
        ));
        MdmFormRuleFieldDto field = new MdmFormRuleFieldDto();
        field.setFormRuleCode("R1");
        field.setFieldCode("$.name");
        when(mdmFormRuleFieldMapper.get4Cache()).thenReturn(List.of(field));
        MdmFormRuleFieldValidatorDto validator = new MdmFormRuleFieldValidatorDto();
        validator.setFormRuleCode("R1");
        validator.setFieldCode("$.name");
        validator.setValidatorType("REQUIRED");
        when(mdmFormRuleFieldValidatorMapper.get4Cache()).thenReturn(List.of(validator));

        MdmFormRuleDto matched = formRuleCache.getFormRule("POST", "/save");
        assertNotNull(matched);
        assertEquals(1, matched.getFields().size());
        assertEquals(1, matched.getFields().get(0).getValidators().size());

        // R2 无字段，getFormRule 未命中返回 null
        assertNull(formRuleCache.getFormRule("GET", "/query").getFields());
        assertNull(formRuleCache.getFormRule("DELETE", "/save"));
    }

    @Test
    void getFormRuleShouldHitLocalCache() {
        MdmFormRuleDto cached = rule("R1", "POST", "/save");
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", cached));

        assertSame(cached, formRuleCache.getFormRule("POST", "/save"));
        verify(mdmFormRuleMapper, never()).get4Cache();
    }

    @Test
    void clearCacheShouldWriteRedisFlagAndReinit() {
        mockRedisOps();
        when(mdmFormRuleMapper.get4Cache()).thenReturn(List.of());

        formRuleCache.clearCache();

        verify(boundValueOps).set(anyString());
        verify(boundValueOps).expire(1, TimeUnit.MINUTES);
    }

    @Test
    void autoReflashShouldInitWhenLocalCacheEmpty() {
        when(mdmFormRuleMapper.get4Cache()).thenReturn(List.of());

        formRuleCache.autoReflash();

        assertNotNull(ReflectionTestUtils.getField(FormRuleCache.class, "CACHE_ITEM"));
    }

    @Test
    void autoReflashShouldSkipWhenRedisFlagAbsent() {
        mockRedisOps();
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", rule("R1", "POST", "/save")));
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_TIME", System.currentTimeMillis());
        when(boundValueOps.get()).thenReturn(null);

        formRuleCache.autoReflash();

        verify(mdmFormRuleMapper, never()).get4Cache();
    }

    @Test
    void autoReflashShouldSkipWhenLocalCacheNewer() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", rule("R1", "POST", "/save")));
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_TIME", now + 2_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now));

        formRuleCache.autoReflash();

        verify(mdmFormRuleMapper, never()).get4Cache();
    }

    @Test
    void autoReflashShouldSkipWhenFlagExpired() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        // 本地缓存与 redis 标记同为过期时间：通过"本地更新"检查后命中"超过 1 分钟"跳过分支
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", rule("R1", "POST", "/save")));
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_TIME", now - 61_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now - 61_000));

        formRuleCache.autoReflash();

        verify(mdmFormRuleMapper, never()).get4Cache();
    }

    @Test
    void autoReflashShouldSkipInitByFiveSecondGuard() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", rule("R1", "POST", "/save")));
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_TIME", now - 100);
        when(boundValueOps.get()).thenReturn(String.valueOf(now));

        formRuleCache.autoReflash();

        verify(mdmFormRuleMapper, never()).get4Cache();
    }

    @Test
    void autoReflashShouldFullReloadWhenGuardExpired() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", rule("R1", "POST", "/save")));
        ReflectionTestUtils.setField(FormRuleCache.class, "CACHE_TIME", now - 6_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now - 200));
        when(mdmFormRuleMapper.get4Cache()).thenReturn(List.of(rule("R9", "PUT", "/update")));
        when(mdmFormRuleFieldMapper.get4Cache()).thenReturn(List.of());
        when(mdmFormRuleFieldValidatorMapper.get4Cache()).thenReturn(List.of());

        formRuleCache.autoReflash();

        Map<?, ?> cache = (Map<?, ?>) ReflectionTestUtils.getField(FormRuleCache.class, "CACHE_ITEM");
        assertNotNull(cache.get("PUT:/update"));
    }

}
