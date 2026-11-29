package com.wkclz.micro.dict.cache;

import com.wkclz.micro.dict.bean.entity.MdmDict;
import com.wkclz.micro.dict.bean.entity.MdmDictItem;
import com.wkclz.micro.dict.mapper.MdmDictItemMapper;
import com.wkclz.micro.dict.mapper.MdmDictMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 字典缓存单元测试：mock Redis 与 Mapper，覆盖 Pub/Sub 注册、消息刷新、防抖（3 秒）与各加载分支
 * 静态缓存状态（CACHE_TIME/CACHE_DICT）在每个用例前后重置，避免跨用例污染
 */
@ExtendWith(MockitoExtension.class)
class DictCacheTest {

    private static final String CACHE_CHANNEL = "sh:micro:dict:cache:refresh";

    @Mock
    private MdmDictMapper mdmDictMapper;
    @Mock
    private MdmDictItemMapper mdmDictItemMapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private RedisMessageListenerContainer redisMessageListenerContainer;

    private DictCache dictCache;

    @BeforeEach
    void setUp() {
        dictCache = new DictCache();
        ReflectionTestUtils.setField(dictCache, "mdmDictMapper", mdmDictMapper);
        ReflectionTestUtils.setField(dictCache, "mdmDictItemMapper", mdmDictItemMapper);
        ReflectionTestUtils.setField(dictCache, "stringRedisTemplate", stringRedisTemplate);
        ReflectionTestUtils.setField(dictCache, "redisMessageListenerContainer", redisMessageListenerContainer);
        resetStaticState();
    }

    @AfterEach
    void tearDown() {
        resetStaticState();
    }

    private void resetStaticState() {
        ReflectionTestUtils.setField(DictCache.class, "CACHE_TIME", 0L);
        ReflectionTestUtils.setField(DictCache.class, "CACHE_DICT", null);
    }

    private MdmDict dict(String dictType) {
        MdmDict dict = new MdmDict();
        dict.setDictType(dictType);
        return dict;
    }

    private MdmDictItem item(String dictType, String dictValue, String dictLabel) {
        MdmDictItem item = new MdmDictItem();
        item.setDictType(dictType);
        item.setDictValue(dictValue);
        item.setDictLabel(dictLabel);
        return item;
    }

    private void preloadCache() {
        when(mdmDictMapper.dicts4Cache()).thenReturn(List.of(dict("COLOR")));
        when(mdmDictItemMapper.dictItems4Cache()).thenReturn(List.of(item("COLOR", "RED", "红色")));
        dictCache.get("COLOR");
    }

    @Test
    void initShouldRegisterListenerAndLoadCache() {
        when(mdmDictMapper.dicts4Cache()).thenReturn(List.of(dict("COLOR")));
        when(mdmDictItemMapper.dictItems4Cache()).thenReturn(List.of(item("COLOR", "RED", "红色")));

        dictCache.init();

        ArgumentCaptor<ChannelTopic> topicCaptor = ArgumentCaptor.forClass(ChannelTopic.class);
        verify(redisMessageListenerContainer).addMessageListener(same(dictCache), topicCaptor.capture());
        assertEquals(CACHE_CHANNEL, topicCaptor.getValue().getTopic());
        assertEquals("红色", dictCache.get("COLOR", "RED"));
    }

    @Test
    void onMessageShouldReloadCache() {
        preloadCache();
        // 缓存新鲜期内收到通知仍会尝试 loadCache，但因防抖跳过 DB
        dictCache.onMessage(mock(Message.class), null);
        verify(mdmDictMapper).dicts4Cache();
        verifyNoMoreInteractions(mdmDictMapper);
    }

    @Test
    void onMessageShouldReloadFromDbWhenCacheStale() {
        preloadCache();
        clearInvocationsQuietly();
        // 缓存陈旧（CACHE_TIME 归零）时消息触发重建
        ReflectionTestUtils.setField(DictCache.class, "CACHE_TIME", 0L);
        dictCache.onMessage(mock(Message.class), null);
        verify(mdmDictMapper).dicts4Cache();
    }

    @Test
    void clearCacheShouldPublishAndReload() {
        preloadCache();
        clearInvocationsQuietly();

        dictCache.clearCache();

        verify(stringRedisTemplate).convertAndSend(eq(CACHE_CHANNEL), any(String.class));
        // 刚预加载过（3 秒内），防抖生效，不再查库
        verifyNoInteractions(mdmDictMapper);
    }

    @Test
    void clearCacheShouldReloadFromDbWhenStale() {
        preloadCache();
        clearInvocationsQuietly();
        ReflectionTestUtils.setField(DictCache.class, "CACHE_TIME", 0L);

        dictCache.clearCache();

        verify(stringRedisTemplate).convertAndSend(eq(CACHE_CHANNEL), any(String.class));
        verify(mdmDictMapper).dicts4Cache();
    }

    @Test
    void getShouldReturnNullWhenDictKeyBlank() {
        preloadCache();
        assertNull(dictCache.get("COLOR", " "));
        assertNull(dictCache.get("COLOR", null));
    }

    @Test
    void getShouldReturnEmptyMapWhenDictTypeBlank() {
        assertTrue(dictCache.get(" ").isEmpty());
        assertTrue(dictCache.get(null).isEmpty());
        verifyNoInteractions(mdmDictMapper);
    }

    @Test
    void getShouldReturnNullWhenDictTypeNotFound() {
        preloadCache();
        assertNull(dictCache.get("SIZE"));
        // 字典类型不存在时，带 key 查询同样返回 null
        assertNull(dictCache.get("SIZE", "M"));
    }

    @Test
    void getShouldLoadWhenCacheNull() {
        when(mdmDictMapper.dicts4Cache()).thenReturn(List.of(dict("COLOR")));
        when(mdmDictItemMapper.dictItems4Cache()).thenReturn(List.of(item("COLOR", "RED", "红色")));

        // CACHE_DICT 为 null 时首次 get 触发加载
        assertEquals("红色", dictCache.get("COLOR", "RED"));
        assertEquals("红色", dictCache.get("COLOR").get("RED"));
    }

    @Test
    void loadCacheShouldHandleEmptyDicts() {
        when(mdmDictMapper.dicts4Cache()).thenReturn(Collections.emptyList());

        // 无字典时静态缓存为空 Map，任何类型均取不到
        assertNull(dictCache.get("COLOR"));
        verifyNoInteractions(mdmDictItemMapper);
    }

    @Test
    void loadCacheShouldSkipDictWithNullType() {
        when(mdmDictMapper.dicts4Cache()).thenReturn(List.of(dict(null)));
        when(mdmDictItemMapper.dictItems4Cache()).thenReturn(Collections.emptyList());

        // dictType 为 null 的字典被跳过，静态缓存为空 Map
        assertNull(dictCache.get("COLOR"));
    }

    @Test
    void loadCacheShouldFilterItemWithNullType() {
        when(mdmDictMapper.dicts4Cache()).thenReturn(List.of(dict("COLOR")));
        when(mdmDictItemMapper.dictItems4Cache()).thenReturn(List.of(item(null, "RED", "红色")));

        // dictType 为 null 的项被过滤，COLOR 字典无可用项
        Map<String, String> itemMap = dictCache.get("COLOR");
        assertTrue(itemMap.isEmpty());
    }

    @Test
    void loadCacheShouldSkipItemWithNullValue() {
        when(mdmDictMapper.dicts4Cache()).thenReturn(List.of(dict("COLOR")));
        when(mdmDictItemMapper.dictItems4Cache())
                .thenReturn(List.of(item("COLOR", null, "空值项"), item("COLOR", "RED", "红色")));

        Map<String, String> itemMap = dictCache.get("COLOR");
        assertEquals(1, itemMap.size());
        assertEquals("红色", itemMap.get("RED"));
    }

    @Test
    void loadCacheShouldPutEmptyItemMapWhenDictHasNoItems() {
        when(mdmDictMapper.dicts4Cache()).thenReturn(List.of(dict("SIZE")));
        when(mdmDictItemMapper.dictItems4Cache()).thenReturn(List.of(item("COLOR", "RED", "红色")));

        Map<String, String> itemMap = dictCache.get("SIZE");
        assertTrue(itemMap.isEmpty());
    }

    @Test
    void cacheShouldDebounceRepeatLoadWithinThreeSeconds() {
        preloadCache();
        clearInvocationsQuietly();

        // 再次查询：缓存新鲜，不触发 DB
        Map<String, String> first = dictCache.get("COLOR");
        Map<String, String> second = dictCache.get("COLOR");
        assertSame(first, second);
        verifyNoInteractions(mdmDictMapper);
    }

    @Test
    void cacheShouldReturnStaticEmptyMapWhenInitializedElsewhere() {
        // 其他实例已加载过缓存时，新实例 get 直接读静态缓存，不再查库
        Map<String, Map<String, String>> staticCache = new HashMap<>();
        staticCache.put("COLOR", Map.of("RED", "红色"));
        ReflectionTestUtils.setField(DictCache.class, "CACHE_DICT", staticCache);
        ReflectionTestUtils.setField(DictCache.class, "CACHE_TIME", System.currentTimeMillis());

        assertEquals("红色", dictCache.get("COLOR", "RED"));
        verifyNoInteractions(mdmDictMapper);
    }

    private void clearInvocationsQuietly() {
        clearInvocations(mdmDictMapper, mdmDictItemMapper);
    }

}
