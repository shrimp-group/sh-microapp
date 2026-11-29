package com.wkclz.micro.material.cache;

import com.wkclz.micro.material.bean.entity.MdmMaterialGroup;
import com.wkclz.micro.material.mapper.MdmMaterialGroupMapper;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 分组缓存单元测试（mock Redis 与 Mapper，静态缓存字段逐用例重置）
 * 覆盖：监听器注册、刷新通知、本地加载、3 秒防抖、SYSTEM/PERSONAL 分组读取
 */
@ExtendWith(MockitoExtension.class)
class MaterialGroupCacheTest {

    @Mock
    private MdmMaterialGroupMapper groupMapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private RedisMessageListenerContainer listenerContainer;
    @Mock
    private Message message;

    private MaterialGroupCache groupCache;

    @BeforeEach
    void setUp() {
        // 重置静态缓存，避免用例间防抖窗口互相影响
        ReflectionTestUtils.setField(MaterialGroupCache.class, "CACHE_GROUPS", null);
        ReflectionTestUtils.setField(MaterialGroupCache.class, "CACHE_TIME", 0L);

        groupCache = new MaterialGroupCache();
        ReflectionTestUtils.setField(groupCache, "mdmMaterialGroupMapper", groupMapper);
        ReflectionTestUtils.setField(groupCache, "stringRedisTemplate", stringRedisTemplate);
        ReflectionTestUtils.setField(groupCache, "redisMessageListenerContainer", listenerContainer);
    }

    private MdmMaterialGroup group(String groupCode, String groupType, String userCode) {
        MdmMaterialGroup group = new MdmMaterialGroup();
        group.setGroupCode(groupCode);
        group.setParentCode("0");
        group.setGroupType(groupType);
        group.setUserCode(userCode);
        group.setTenantCode("T001");
        return group;
    }

    @Test
    void initShouldRegisterListenerAndLoadCache() {
        when(groupMapper.getGroups4Cache()).thenReturn(List.of());

        groupCache.init();

        ArgumentCaptor<ChannelTopic> topicCaptor = ArgumentCaptor.forClass(ChannelTopic.class);
        verify(listenerContainer).addMessageListener(eq(groupCache), topicCaptor.capture());
        assertEquals("sh:micro:material:group:cache:refresh", topicCaptor.getValue().getTopic());
        Map<?, ?> cache = (Map<?, ?>) ReflectionTestUtils.getField(MaterialGroupCache.class, "CACHE_GROUPS");
        assertNotNull(cache);
        assertTrue(cache.isEmpty());
    }

    @Test
    void onMessageShouldReloadCache() {
        MdmMaterialGroup system = group("G1", "SYSTEM", null);
        when(groupMapper.getGroups4Cache()).thenReturn(List.of(system));

        groupCache.onMessage(message, null);

        Map<?, ?> cache = (Map<?, ?>) ReflectionTestUtils.getField(MaterialGroupCache.class, "CACHE_GROUPS");
        assertNotNull(cache);
        assertEquals(1, cache.size());
        assertEquals(1, ((List<?>) cache.get("T001:SYSTEM")).size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void clearCacheShouldPublishAndReload() {
        when(groupMapper.getGroups4Cache()).thenReturn(List.of());

        groupCache.clearCache();

        verify(stringRedisTemplate).convertAndSend(eq("sh:micro:material:group:cache:refresh"), any(String.class));
        Map<String, List<MdmMaterialGroup>> cache =
                (Map<String, List<MdmMaterialGroup>>) ReflectionTestUtils.getField(MaterialGroupCache.class, "CACHE_GROUPS");
        assertNotNull(cache);
    }

    @Test
    void loadCacheShouldGroupSystemAndPersonalSeparately() {
        MdmMaterialGroup system = group("G1", "SYSTEM", null);
        MdmMaterialGroup personal = group("G2", "PERSONAL", "U001");
        when(groupMapper.getGroups4Cache()).thenReturn(List.of(system, personal));

        List<MdmMaterialGroup> result = groupCache.get("T001", "U001");

        assertEquals(2, result.size());
        assertEquals("G1", result.get(0).getGroupCode());
        assertEquals("G2", result.get(1).getGroupCode());
    }

    @Test
    void getShouldPreferFreshCacheWithoutReload() {
        Map<String, List<MdmMaterialGroup>> cached = new HashMap<>();
        cached.put("T001:SYSTEM", List.of(group("G1", "SYSTEM", null)));
        cached.put("T001:U001", List.of(group("G2", "PERSONAL", "U001")));
        ReflectionTestUtils.setField(MaterialGroupCache.class, "CACHE_GROUPS", cached);
        ReflectionTestUtils.setField(MaterialGroupCache.class, "CACHE_TIME", System.currentTimeMillis());

        List<MdmMaterialGroup> result = groupCache.get("T001", "U001");

        assertEquals(2, result.size());
        verifyNoInteractions(groupMapper);
    }

    @Test
    void getShouldReturnEmptyListWhenCacheEmpty() {
        ReflectionTestUtils.setField(MaterialGroupCache.class, "CACHE_GROUPS", new HashMap<>());
        ReflectionTestUtils.setField(MaterialGroupCache.class, "CACHE_TIME", System.currentTimeMillis());

        List<MdmMaterialGroup> result = groupCache.get("T001", "U001");

        assertTrue(result.isEmpty());
        verifyNoInteractions(groupMapper);
    }

    @Test
    void loadCacheShouldSkipWithinDebounceWindow() {
        Map<String, List<MdmMaterialGroup>> cached = new HashMap<>();
        cached.put("T001:U001", List.of(group("G2", "PERSONAL", "U001")));
        ReflectionTestUtils.setField(MaterialGroupCache.class, "CACHE_GROUPS", cached);
        ReflectionTestUtils.setField(MaterialGroupCache.class, "CACHE_TIME", System.currentTimeMillis());

        groupCache.clearCache();

        verify(stringRedisTemplate).convertAndSend(eq("sh:micro:material:group:cache:refresh"), any(String.class));
        verifyNoInteractions(groupMapper);
    }

    @Test
    void getShouldReturnPersonalOnlyWhenSystemAbsent() {
        MdmMaterialGroup personal = group("G2", "PERSONAL", "U001");
        when(groupMapper.getGroups4Cache()).thenReturn(List.of(personal));

        List<MdmMaterialGroup> result = groupCache.get("T001", "U001");

        assertEquals(1, result.size());
        assertEquals("G2", result.get(0).getGroupCode());
    }
}
