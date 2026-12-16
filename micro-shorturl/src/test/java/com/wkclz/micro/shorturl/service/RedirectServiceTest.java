package com.wkclz.micro.shorturl.service;

import com.wkclz.micro.shorturl.bean.dto.CachedLink;
import com.wkclz.micro.shorturl.bean.entity.SuLink;
import com.wkclz.micro.shorturl.bean.entity.SuVisitLog;
import com.wkclz.micro.shorturl.mapper.SuLinkMapper;
import com.wkclz.redis.helper.RedisHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 短链跳转解析单元测试（纯 Mockito，不依赖 Spring 上下文）
 * RedisHelper/ObjectMapper 等字段通过 ReflectionTestUtils 手动注入
 */
@ExtendWith(MockitoExtension.class)
class RedirectServiceTest {

    private static final String KEY = "micro-shorturl:code:abc234";
    private static final long ONE_DAY_MS = 86_400_000L;

    @Mock
    private HttpServletRequest request;

    @Mock
    private RedisHelper redisHelper;

    @Mock
    private SuLinkMapper suLinkMapper;

    @Mock
    private SuVisitLogService suVisitLogService;

    private RedirectService service;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new RedirectService();
        ReflectionTestUtils.setField(service, "redisHelper", redisHelper);
        ReflectionTestUtils.setField(service, "suLinkMapper", suLinkMapper);
        ReflectionTestUtils.setField(service, "suVisitLogService", suVisitLogService);
        ReflectionTestUtils.setField(service, "objectMapper", objectMapper);
    }

    private String positiveJson(Long expireAtEpochMs, Integer status) {
        CachedLink cached = new CachedLink();
        cached.setTargetUrl("https://example.com/a");
        cached.setBizType("mall");
        cached.setExpireAtEpochMs(expireAtEpochMs);
        cached.setStatus(status);
        return objectMapper.writeValueAsString(cached);
    }

    private SuLink link(String targetUrl, String bizType, LocalDateTime expireTime, Integer status) {
        SuLink link = new SuLink();
        link.setId(1L);
        link.setShortCode("abc234");
        link.setTargetUrl(targetUrl);
        link.setBizType(bizType);
        link.setExpireTime(expireTime);
        link.setStatus(status);
        return link;
    }

    @Test
    void resolveShouldReturnNullForInvalidCode() {
        // 格式非法（过短/含非法字符/null）：不触缓存不查库
        assertNull(service.resolve("a", request));
        assertNull(service.resolve("abcdo1", request));
        assertNull(service.resolve(null, request));
        verify(redisHelper, never()).get(anyString());
        verify(suLinkMapper, never()).getByShortCode(anyString());
    }

    @Test
    void resolveShouldReturnNullForNegativeCacheHit() {
        when(redisHelper.get(KEY)).thenReturn("N");

        assertNull(service.resolve("abc234", request));

        verify(suLinkMapper, never()).getByShortCode(anyString());
        verify(suVisitLogService, never()).insert(any(SuVisitLog.class));
    }

    @Test
    void resolveShouldReturnUrlForPositiveCacheHit() {
        when(redisHelper.get(KEY)).thenReturn(positiveJson(System.currentTimeMillis() + ONE_DAY_MS, 1));
        when(request.getHeader("x-forwarded-for")).thenReturn("10.0.0.1");
        when(request.getHeader("User-Agent")).thenReturn("UA");
        when(request.getHeader("Referer")).thenReturn("https://ref.example.com");

        String url = service.resolve("abc234", request);

        assertEquals("https://example.com/a", url);
        ArgumentCaptor<SuVisitLog> captor = ArgumentCaptor.forClass(SuVisitLog.class);
        verify(suVisitLogService).insert(captor.capture());
        assertEquals("abc234", captor.getValue().getShortCode());
        assertEquals("mall", captor.getValue().getBizType());
        assertEquals("10.0.0.1", captor.getValue().getIp());
        assertEquals("UA", captor.getValue().getUserAgent());
        assertEquals("https://ref.example.com", captor.getValue().getReferer());
        verify(suLinkMapper).increaseVisitCount("abc234");
    }

    @Test
    void resolveShouldNegativeCacheWhenCachedLinkExpired() {
        when(redisHelper.get(KEY)).thenReturn(positiveJson(System.currentTimeMillis() - 1000L, 1));

        assertNull(service.resolve("abc234", request));

        verify(redisHelper).set(KEY, "N", 300L, TimeUnit.SECONDS);
        verify(suVisitLogService, never()).insert(any(SuVisitLog.class));
    }

    @Test
    void resolveShouldReturnNullWhenCachedLinkDisabled() {
        when(redisHelper.get(KEY)).thenReturn(positiveJson(System.currentTimeMillis() + ONE_DAY_MS, 0));

        assertNull(service.resolve("abc234", request));

        verify(redisHelper).set(KEY, "N", 300L, TimeUnit.SECONDS);
        verify(suVisitLogService, never()).insert(any(SuVisitLog.class));
    }

    @Test
    void resolveShouldReturnNullWhenCacheCorrupted() {
        when(redisHelper.get(KEY)).thenReturn("not-json{");

        assertNull(service.resolve("abc234", request));

        verify(suVisitLogService, never()).insert(any(SuVisitLog.class));
    }

    @Test
    void resolveShouldLoadFromDbAndCacheOnMiss() {
        // 缓存 miss 回源：expireTime 为空按近似永久处理，写入正缓存并记录访问
        when(suLinkMapper.getByShortCode("abc234")).thenReturn(link("https://example.com/a", "mall", null, 1));

        String url = service.resolve("abc234", request);

        assertEquals("https://example.com/a", url);
        verify(redisHelper).set(eq(KEY), contains("https://example.com/a"), eq(3600L), eq(TimeUnit.SECONDS));
        verify(suVisitLogService).insert(any(SuVisitLog.class));
        verify(suLinkMapper).increaseVisitCount("abc234");
        verify(redisHelper, never()).set(eq(KEY), eq("N"), eq(300L), eq(TimeUnit.SECONDS));
    }

    @Test
    void resolveShouldNegativeCacheWhenLinkMissing() {
        assertNull(service.resolve("abc234", request));

        verify(redisHelper).set(KEY, "N", 300L, TimeUnit.SECONDS);
        verify(suVisitLogService, never()).insert(any(SuVisitLog.class));
        verify(suLinkMapper, never()).increaseVisitCount(anyString());
    }

    @Test
    void resolveShouldNegativeCacheWhenLinkExpired() {
        when(suLinkMapper.getByShortCode("abc234")).thenReturn(
            link("https://example.com/a", "mall", LocalDateTime.now().minusMinutes(1), 1));

        assertNull(service.resolve("abc234", request));

        verify(redisHelper).set(KEY, "N", 300L, TimeUnit.SECONDS);
        verify(suVisitLogService, never()).insert(any(SuVisitLog.class));
    }

    @Test
    void resolveShouldReturnNullWhenLinkDisabled() {
        when(suLinkMapper.getByShortCode("abc234")).thenReturn(
            link("https://example.com/a", "mall", LocalDateTime.now().plusDays(1), 0));

        assertNull(service.resolve("abc234", request));

        verify(redisHelper).set(KEY, "N", 300L, TimeUnit.SECONDS);
        verify(suVisitLogService, never()).insert(any(SuVisitLog.class));
    }

    @Test
    void resolveShouldReturnUrlWhenVisitRecordFails() {
        // 访问记录写入失败被吞掉：不影响跳转
        when(redisHelper.get(KEY)).thenReturn(positiveJson(System.currentTimeMillis() + ONE_DAY_MS, 1));
        when(suVisitLogService.insert(any(SuVisitLog.class))).thenThrow(new RuntimeException("db down"));

        String url = service.resolve("abc234", request);

        assertEquals("https://example.com/a", url);
        verify(suLinkMapper, never()).increaseVisitCount(anyString());
    }

    @Test
    void resolveShouldReturnUrlWhenCacheWriteFails() {
        // 正缓存写入失败被吞掉：本次回源结果仍可跳转
        when(suLinkMapper.getByShortCode("abc234")).thenReturn(
            link("https://example.com/a", "mall", LocalDateTime.now().plusDays(1), 1));
        when(redisHelper.set(eq(KEY), anyString(), eq(3600L), eq(TimeUnit.SECONDS)))
            .thenThrow(new RuntimeException("redis down"));

        String url = service.resolve("abc234", request);

        assertEquals("https://example.com/a", url);
        verify(suVisitLogService).insert(any(SuVisitLog.class));
        verify(suLinkMapper).increaseVisitCount("abc234");
    }

    @Test
    void resolveShouldTruncateLongUserAgentAndReferer() {
        // UA/Referer 超出 DB 列宽 512：入库前截断，不影响跳转
        when(redisHelper.get(KEY)).thenReturn(positiveJson(System.currentTimeMillis() + ONE_DAY_MS, 1));
        when(request.getHeader("x-forwarded-for")).thenReturn("10.0.0.1");
        when(request.getHeader("User-Agent")).thenReturn("u".repeat(600));
        when(request.getHeader("Referer")).thenReturn("r".repeat(600));

        String url = service.resolve("abc234", request);

        assertEquals("https://example.com/a", url);
        ArgumentCaptor<SuVisitLog> captor = ArgumentCaptor.forClass(SuVisitLog.class);
        verify(suVisitLogService).insert(captor.capture());
        assertEquals("u".repeat(512), captor.getValue().getUserAgent());
        assertEquals("r".repeat(512), captor.getValue().getReferer());
    }

}
