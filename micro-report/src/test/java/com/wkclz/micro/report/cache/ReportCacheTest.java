package com.wkclz.micro.report.cache;

import com.wkclz.micro.report.bean.entity.ReportDefinition;
import com.wkclz.micro.report.mapper.ReportDefinitionMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

/**
 * 报表定义缓存单元测试
 * 缓存为类级 static 状态，用 @Order 保证加载/命中/防抖/过期刷新按序覆盖各分支
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@TestMethodOrder(OrderAnnotation.class)
class ReportCacheTest {

    private static final String CHANNEL = "sh:micro:report:cache:refresh";

    @Mock
    private ReportDefinitionMapper reportDefinitionMapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private RedisMessageListenerContainer redisMessageListenerContainer;
    @Mock
    private Message message;

    @InjectMocks
    private ReportCache reportCache;

    private ReportDefinition definition(String reportCode) {
        ReportDefinition def = new ReportDefinition();
        def.setReportCode(reportCode);
        def.setReportName("报表-" + reportCode);
        return def;
    }

    @BeforeEach
    void setUp() {
        // 默认空数据，防抖条件（CACHE_REPORT 非空）不成立，loadCache 全量执行
        lenient().when(reportDefinitionMapper.definitions4Cache()).thenReturn(List.of());
    }

    @Test
    @Order(1)
    void initShouldRegisterListenerAndLoadCache() {
        reportCache.init();

        verify(redisMessageListenerContainer).addMessageListener(eq(reportCache), any(ChannelTopic.class));
        verify(reportDefinitionMapper).definitions4Cache();
    }

    @Test
    @Order(2)
    void getShouldReturnNullForBlankCodeAndLoadWhenCacheEmpty() {
        assertNull(reportCache.get(null));
        assertNull(reportCache.get(""));
        // 缓存为空时触发全量加载：覆盖 CollectionUtils.isNotEmpty 与 reportCode 为 null 的跳过分支
        lenient().when(reportDefinitionMapper.definitions4Cache())
            .thenReturn(List.of(definition("R001"), definition(null)));

        ReportDefinition result = reportCache.get("R001");

        assertEquals("R001", result.getReportCode());
        assertEquals("报表-R001", result.getReportName());
    }

    @Test
    @Order(3)
    void getAllShouldReturnCachedValues() {
        Collection<ReportDefinition> all = reportCache.getAll();

        assertEquals(1, all.size());
        // 未命中的编码直接返回 null，不触发加载
        assertNull(reportCache.get("MISS"));
    }

    @Test
    @Order(4)
    void clearCacheShouldBroadcastAndDebounceReload() {
        // 缓存非空且 3 秒内刚刷新，loadCache 命中防抖分支直接返回
        reportCache.clearCache();

        verify(stringRedisTemplate).convertAndSend(eq(CHANNEL), any());
    }

    @Test
    @Order(5)
    void onMessageShouldReloadAfterDebounceWindow() throws InterruptedException {
        // 等待防抖窗口（3 秒）过期，onMessage 触发全量刷新；mapper 返回 null 覆盖空数据分支
        lenient().when(reportDefinitionMapper.definitions4Cache()).thenReturn(null);
        Thread.sleep(3100);

        reportCache.onMessage(message, null);

        assertTrue(reportCache.getAll().isEmpty());
    }

}
