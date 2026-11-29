package com.wkclz.micro.mask.cache;

import com.wkclz.micro.mask.bean.entity.MdmMaskRule;
import com.wkclz.micro.mask.mapper.MdmMaskRuleMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.BoundValueOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 规则缓存单元测试：mock Redis 与 Mapper，覆盖双级缓存的加载 / 重建 / 定时刷新各分支
 * 静态缓存状态（CACHE_TIME/CACHE_ITEM/CLEAR_FLAG）在每个用例前后重置，避免跨用例污染
 */
@ExtendWith(MockitoExtension.class)
class MaskCacheTest {

    private static final String CACHE_KEY = "sh:micro:mask:cache:time";

    @Mock
    private MdmMaskRuleMapper mapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private BoundValueOperations<String, String> boundValueOperations;

    private MaskCache maskCache;

    @BeforeEach
    void setUp() {
        maskCache = new MaskCache();
        ReflectionTestUtils.setField(maskCache, "mdmMaskRuleMapper", mapper);
        ReflectionTestUtils.setField(maskCache, "stringRedisTemplate", stringRedisTemplate);
        resetStaticState();
    }

    @AfterEach
    void tearDown() {
        resetStaticState();
    }

    private void resetStaticState() {
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_TIME", null);
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_ITEM", null);
        ReflectionTestUtils.setField(MaskCache.class, "CLEAR_FLAG", Boolean.FALSE);
    }

    private void stubRedisValue(String value) {
        lenient().when(stringRedisTemplate.boundValueOps(CACHE_KEY)).thenReturn(boundValueOperations);
        lenient().when(boundValueOperations.get()).thenReturn(value);
    }

    private MdmMaskRule rule(String code) {
        MdmMaskRule rule = new MdmMaskRule();
        rule.setMaskRuleCode(code);
        rule.setMaskRuleName("规则-" + code);
        return rule;
    }

    @Test
    void getMasksShouldLoadFromDbWhenCacheEmpty() {
        when(mapper.rules4Cache()).thenReturn(List.of(rule("R001")));

        List<MdmMaskRule> masks = maskCache.getMasks();

        assertEquals(1, masks.size());
        assertEquals("R001", masks.get(0).getMaskRuleCode());
        // 加载成功后置位变更标记，getClearFlag 消费一次后复位
        assertTrue(MaskCache.getClearFlag());
        assertFalse(MaskCache.getClearFlag());
    }

    @Test
    void getMasksShouldReturnEmptyWhenNoRules() {
        when(mapper.rules4Cache()).thenReturn(Collections.emptyList());

        List<MdmMaskRule> masks = maskCache.getMasks();

        assertTrue(masks.isEmpty());
        assertFalse(MaskCache.getClearFlag());
    }

    @Test
    void getMasksShouldSkipInitWhenCacheFresh() {
        Map<String, MdmMaskRule> cacheItem = new HashMap<>();
        cacheItem.put("R001", rule("R001"));
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_ITEM", cacheItem);
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_TIME", System.currentTimeMillis());

        List<MdmMaskRule> masks = maskCache.getMasks();

        assertEquals(1, masks.size());
        verifyNoInteractions(mapper);
    }

    @Test
    void clearCacheShouldWriteRedisAndRebuild() {
        when(stringRedisTemplate.boundValueOps(CACHE_KEY)).thenReturn(boundValueOperations);
        when(mapper.rules4Cache()).thenReturn(List.of(rule("R002")));

        maskCache.clearCache();

        verify(boundValueOperations).set(anyString());
        verify(boundValueOperations).expire(1, TimeUnit.MINUTES);
        assertEquals(1, maskCache.getMasks().size());
    }

    @Test
    void autoReflashShouldInitWhenCacheEmpty() {
        when(mapper.rules4Cache()).thenReturn(Collections.emptyList());

        maskCache.autoReflash();

        verify(mapper).rules4Cache();
    }

    @Test
    void autoReflashShouldSkipWhenRedisTimeNull() {
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_ITEM", new HashMap<String, MdmMaskRule>());
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_TIME", 1L);
        stubRedisValue(null);

        maskCache.autoReflash();

        verifyNoInteractions(mapper);
    }

    @Test
    void autoReflashShouldSkipWhenLocalCacheNewer() {
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_ITEM", new HashMap<String, MdmMaskRule>());
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_TIME", System.currentTimeMillis());
        stubRedisValue("1000");

        maskCache.autoReflash();

        verifyNoInteractions(mapper);
    }

    @Test
    void autoReflashShouldSkipWhenChangeTooOld() {
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_ITEM", new HashMap<String, MdmMaskRule>());
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_TIME", 0L);
        stubRedisValue(String.valueOf(System.currentTimeMillis() - 61_000));

        maskCache.autoReflash();

        verifyNoInteractions(mapper);
    }

    @Test
    void autoReflashShouldRebuildWhenChangeRecent() {
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_ITEM", new HashMap<String, MdmMaskRule>());
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_TIME", 0L);
        stubRedisValue(String.valueOf(System.currentTimeMillis()));
        when(mapper.rules4Cache()).thenReturn(List.of(rule("R003")));

        maskCache.autoReflash();

        assertTrue(MaskCache.getClearFlag());
        assertEquals(1, maskCache.getMasks().size());
    }

    @Test
    void autoReflashShouldSkipRebuildWhenCacheFresh() {
        // 缓存 5 秒内刚刷新过：即使 Redis 时间戳更新也不重建
        Map<String, MdmMaskRule> cacheItem = new HashMap<>();
        cacheItem.put("R004", rule("R004"));
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_ITEM", cacheItem);
        ReflectionTestUtils.setField(MaskCache.class, "CACHE_TIME", System.currentTimeMillis());
        stubRedisValue(String.valueOf(System.currentTimeMillis()));

        maskCache.autoReflash();

        verifyNoInteractions(mapper);
    }

}
