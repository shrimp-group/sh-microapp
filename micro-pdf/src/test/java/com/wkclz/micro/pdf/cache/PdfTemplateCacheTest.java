package com.wkclz.micro.pdf.cache;

import com.wkclz.micro.pdf.bean.entity.MdmPdfTemplate;
import com.wkclz.micro.pdf.mapper.MdmPdfTemplateMapper;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * PDF 模板缓存单元测试：mock Redis 与 Mapper，覆盖加载 / 重建 / 定时刷新各分支
 * 静态缓存状态（CACHE_TIME/CACHE_ITEM/CLEAR_FLAG）在每个用例前后重置，避免跨用例污染
 */
@ExtendWith(MockitoExtension.class)
class PdfTemplateCacheTest {

    private static final String CACHE_KEY = "sh:micro:pdf:cache:time";

    @Mock
    private MdmPdfTemplateMapper mapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private BoundValueOperations<String, String> boundValueOperations;

    private PdfTemplateCache cache;

    @BeforeEach
    void setUp() {
        cache = new PdfTemplateCache();
        ReflectionTestUtils.setField(cache, "mdmPdfTemplateMapper", mapper);
        ReflectionTestUtils.setField(cache, "stringRedisTemplate", stringRedisTemplate);
        resetStaticState();
    }

    @AfterEach
    void tearDown() {
        resetStaticState();
    }

    private void resetStaticState() {
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_TIME", null);
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_ITEM", null);
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CLEAR_FLAG", Boolean.FALSE);
    }

    private void stubRedisValue(String value) {
        lenient().when(stringRedisTemplate.boundValueOps(CACHE_KEY)).thenReturn(boundValueOperations);
        lenient().when(boundValueOperations.get()).thenReturn(value);
    }

    private MdmPdfTemplate template(String code) {
        MdmPdfTemplate template = new MdmPdfTemplate();
        template.setTemplateCode(code);
        template.setTemplateName("模板-" + code);
        return template;
    }

    @Test
    void getPdfTemplateShouldReturnNullWhenCodeBlank() {
        assertNull(cache.getPdfTemplate(" "));
        verifyNoInteractions(mapper);
    }

    @Test
    void getPdfTemplateShouldLoadFromDbWhenCacheEmpty() {
        when(mapper.get4Cache()).thenReturn(List.of(template("T001")));

        MdmPdfTemplate dto = cache.getPdfTemplate("T001");

        assertNotNull(dto);
        assertEquals("T001", dto.getTemplateCode());
        // 加载成功后置位变更标记，getClearFlag 消费一次后复位
        assertTrue(PdfTemplateCache.getClearFlag());
        assertFalse(PdfTemplateCache.getClearFlag());
    }

    @Test
    void getPdfTemplateShouldReturnNullAndPutPlaceholderWhenDbEmpty() {
        when(mapper.get4Cache()).thenReturn(Collections.emptyList());

        MdmPdfTemplate dto = cache.getPdfTemplate("T404");

        // 不存在的 templateCode 写入空占位，避免反复查库
        assertNull(dto);
    }

    @Test
    void getPdfTemplateShouldHitLocalCache() {
        Map<String, MdmPdfTemplate> cacheItem = new HashMap<>();
        cacheItem.put("T001", template("T001"));
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_ITEM", cacheItem);

        MdmPdfTemplate dto = cache.getPdfTemplate("T001");

        assertEquals("T001", dto.getTemplateCode());
        verifyNoInteractions(mapper);
    }

    @Test
    void getPdfTemplateShouldReturnNullForPlaceholderEntry() {
        // 本地已有占位（templateCode 为 null）：直接返回 null，不触发查库
        Map<String, MdmPdfTemplate> cacheItem = new HashMap<>();
        cacheItem.put("T404", new MdmPdfTemplate());
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_ITEM", cacheItem);

        MdmPdfTemplate dto = cache.getPdfTemplate("T404");

        assertNull(dto);
        verifyNoInteractions(mapper);
    }

    @Test
    void clearCacheShouldWriteRedisAndRebuild() {
        when(stringRedisTemplate.boundValueOps(CACHE_KEY)).thenReturn(boundValueOperations);
        when(mapper.get4Cache()).thenReturn(List.of(template("T002")));

        cache.clearCache();

        verify(boundValueOperations).set(anyString());
        verify(boundValueOperations).expire(1, TimeUnit.MINUTES);
        assertTrue(PdfTemplateCache.getClearFlag());
    }

    @Test
    void autoReflashShouldInitWhenCacheEmpty() {
        when(mapper.get4Cache()).thenReturn(Collections.emptyList());

        cache.autoReflash();

        verify(mapper).get4Cache();
    }

    @Test
    void autoReflashShouldSkipWhenRedisTimeNull() {
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_ITEM", new HashMap<String, MdmPdfTemplate>());
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_TIME", 1L);
        stubRedisValue(null);

        cache.autoReflash();

        verifyNoInteractions(mapper);
    }

    @Test
    void autoReflashShouldSkipWhenLocalCacheNewer() {
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_ITEM", new HashMap<String, MdmPdfTemplate>());
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_TIME", System.currentTimeMillis());
        stubRedisValue("1000");

        cache.autoReflash();

        verifyNoInteractions(mapper);
    }

    @Test
    void autoReflashShouldSkipWhenChangeTooOld() {
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_ITEM", new HashMap<String, MdmPdfTemplate>());
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_TIME", 0L);
        stubRedisValue(String.valueOf(System.currentTimeMillis() - 61_000));

        cache.autoReflash();

        verifyNoInteractions(mapper);
    }

    @Test
    void autoReflashShouldRebuildWhenChangeRecent() {
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_ITEM", new HashMap<String, MdmPdfTemplate>());
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_TIME", 0L);
        stubRedisValue(String.valueOf(System.currentTimeMillis()));
        when(mapper.get4Cache()).thenReturn(List.of(template("T003")));

        cache.autoReflash();

        assertTrue(PdfTemplateCache.getClearFlag());
    }

    @Test
    void autoReflashShouldSkipRebuildWhenCacheFresh() {
        // 缓存 5 秒内刚刷新过：init 防抖直接返回
        Map<String, MdmPdfTemplate> cacheItem = new HashMap<>();
        cacheItem.put("T001", template("T001"));
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_ITEM", cacheItem);
        ReflectionTestUtils.setField(PdfTemplateCache.class, "CACHE_TIME", System.currentTimeMillis());
        stubRedisValue(String.valueOf(System.currentTimeMillis()));

        cache.autoReflash();

        verifyNoInteractions(mapper);
    }
}
