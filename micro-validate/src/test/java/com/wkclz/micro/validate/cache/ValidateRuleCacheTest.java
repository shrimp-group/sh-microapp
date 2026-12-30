package com.wkclz.micro.validate.cache;

import com.wkclz.micro.validate.bean.dto.ValidateRuleDto;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldDto;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldMapper;
import com.wkclz.micro.validate.mapper.ValidateRuleFieldValidatorMapper;
import com.wkclz.micro.validate.mapper.ValidateRuleMapper;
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
 * ValidateRuleCache 单元测试：method+uri 键构建、字段/验证器分组装载、Redis 时间戳轮询分支
 */
@ExtendWith(MockitoExtension.class)
class ValidateRuleCacheTest {

    @Mock
    private ValidateRuleMapper validateRuleMapper;
    @Mock
    private ValidateRuleFieldMapper validateRuleFieldMapper;
    @Mock
    private ValidateRuleFieldValidatorMapper validateRuleFieldValidatorMapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private BoundValueOperations<String, String> boundValueOps;

    private ValidateRuleCache validateRuleCache;

    @BeforeEach
    void setUp() {
        validateRuleCache = new ValidateRuleCache();
        ReflectionTestUtils.setField(validateRuleCache, "validateRuleMapper", validateRuleMapper);
        ReflectionTestUtils.setField(validateRuleCache, "validateRuleFieldMapper", validateRuleFieldMapper);
        ReflectionTestUtils.setField(validateRuleCache, "validateRuleFieldValidatorMapper", validateRuleFieldValidatorMapper);
        ReflectionTestUtils.setField(validateRuleCache, "stringRedisTemplate", stringRedisTemplate);
        resetStaticCache();
    }

    @AfterEach
    void tearDown() {
        resetStaticCache();
    }

    private static void resetStaticCache() {
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_TIME", null);
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_ITEM", null);
    }

    private void mockRedisOps() {
        when(stringRedisTemplate.boundValueOps(anyString())).thenReturn(boundValueOps);
    }

    private ValidateRuleDto rule(String formRuleCode, String method, String uri) {
        ValidateRuleDto dto = new ValidateRuleDto();
        dto.setFormRuleCode(formRuleCode);
        dto.setApiMethod(method);
        dto.setApiUri(uri);
        return dto;
    }

    @Test
    void getFormRuleShouldReturnNullForBlankInput() {
        assertNull(validateRuleCache.getValidateRule(null, "/x"));
        assertNull(validateRuleCache.getValidateRule("POST", " "));
    }

    @Test
    void getFormRuleShouldInitAndGroupFieldsValidators() {
        when(validateRuleMapper.get4Cache()).thenReturn(List.of(
                rule("R1", "POST", "/save"),
                rule("R2", "GET", "/query")
        ));
        ValidateRuleFieldDto field = new ValidateRuleFieldDto();
        field.setFormRuleCode("R1");
        field.setFieldCode("$.name");
        when(validateRuleFieldMapper.get4Cache()).thenReturn(List.of(field));
        ValidateRuleFieldValidatorDto validator = new ValidateRuleFieldValidatorDto();
        validator.setFormRuleCode("R1");
        validator.setFieldCode("$.name");
        validator.setValidatorType("REQUIRED");
        when(validateRuleFieldValidatorMapper.get4Cache()).thenReturn(List.of(validator));

        ValidateRuleDto matched = validateRuleCache.getValidateRule("POST", "/save");
        assertNotNull(matched);
        assertEquals(1, matched.getFields().size());
        assertEquals(1, matched.getFields().get(0).getValidators().size());

        // R2 无字段，getFormRule 未命中返回 null
        assertNull(validateRuleCache.getValidateRule("GET", "/query").getFields());
        assertNull(validateRuleCache.getValidateRule("DELETE", "/save"));
    }

    @Test
    void getFormRuleShouldHitLocalCache() {
        ValidateRuleDto cached = rule("R1", "POST", "/save");
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", cached));

        assertSame(cached, validateRuleCache.getValidateRule("POST", "/save"));
        verify(validateRuleMapper, never()).get4Cache();
    }

    @Test
    void clearCacheShouldWriteRedisFlagAndReinit() {
        mockRedisOps();
        when(validateRuleMapper.get4Cache()).thenReturn(List.of());

        validateRuleCache.clearCache();

        verify(boundValueOps).set(anyString());
        verify(boundValueOps).expire(1, TimeUnit.MINUTES);
    }

    @Test
    void autoReflashShouldInitWhenLocalCacheEmpty() {
        when(validateRuleMapper.get4Cache()).thenReturn(List.of());

        validateRuleCache.autoReflash();

        assertNotNull(ReflectionTestUtils.getField(ValidateRuleCache.class, "CACHE_ITEM"));
    }

    @Test
    void autoReflashShouldSkipWhenRedisFlagAbsent() {
        mockRedisOps();
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", rule("R1", "POST", "/save")));
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_TIME", System.currentTimeMillis());
        when(boundValueOps.get()).thenReturn(null);

        validateRuleCache.autoReflash();

        verify(validateRuleMapper, never()).get4Cache();
    }

    @Test
    void autoReflashShouldSkipWhenLocalCacheNewer() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", rule("R1", "POST", "/save")));
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_TIME", now + 2_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now));

        validateRuleCache.autoReflash();

        verify(validateRuleMapper, never()).get4Cache();
    }

    @Test
    void autoReflashShouldSkipWhenFlagExpired() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        // 本地缓存与 redis 标记同为过期时间：通过"本地更新"检查后命中"超过 1 分钟"跳过分支
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", rule("R1", "POST", "/save")));
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_TIME", now - 61_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now - 61_000));

        validateRuleCache.autoReflash();

        verify(validateRuleMapper, never()).get4Cache();
    }

    @Test
    void autoReflashShouldSkipInitByFiveSecondGuard() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", rule("R1", "POST", "/save")));
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_TIME", now - 100);
        when(boundValueOps.get()).thenReturn(String.valueOf(now));

        validateRuleCache.autoReflash();

        verify(validateRuleMapper, never()).get4Cache();
    }

    @Test
    void autoReflashShouldFullReloadWhenGuardExpired() {
        mockRedisOps();
        long now = System.currentTimeMillis();
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_ITEM", Map.of("POST:/save", rule("R1", "POST", "/save")));
        ReflectionTestUtils.setField(ValidateRuleCache.class, "CACHE_TIME", now - 6_000);
        when(boundValueOps.get()).thenReturn(String.valueOf(now - 200));
        when(validateRuleMapper.get4Cache()).thenReturn(List.of(rule("R9", "PUT", "/update")));
        when(validateRuleFieldMapper.get4Cache()).thenReturn(List.of());
        when(validateRuleFieldValidatorMapper.get4Cache()).thenReturn(List.of());

        validateRuleCache.autoReflash();

        Map<?, ?> cache = (Map<?, ?>) ReflectionTestUtils.getField(ValidateRuleCache.class, "CACHE_ITEM");
        assertNotNull(cache.get("PUT:/update"));
    }

}
