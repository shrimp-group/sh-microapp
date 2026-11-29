package com.wkclz.micro.pay.cache;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.pay.bean.entity.PayAlipayConfig;
import com.wkclz.micro.pay.mapper.PayAlipayConfigMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.BoundValueOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 支付宝客户端缓存单元测试（Redis 与 Mapper 全部 mock）
 */
@ExtendWith(MockitoExtension.class)
class AlipayClientCacheTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private PayAlipayConfigMapper payAlipayConfigMapper;

    @InjectMocks
    private AlipayClientCache cache;

    @SuppressWarnings("unchecked")
    private static void setStatic(String name, Object value) throws Exception {
        Field field = AlipayClientCache.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    private static Object getStatic(String name) throws Exception {
        Field field = AlipayClientCache.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    @AfterEach
    void resetStaticCache() throws Exception {
        setStatic("CACHE_TIME", null);
        setStatic("CACHE_ALIPAY", new HashMap<String, Object>());
        setStatic("CACHE_CONFIG", new HashMap<String, Object>());
    }

    @SuppressWarnings("unchecked")
    private BoundValueOperations<String, String> mockRedisOps(String redisValue) {
        BoundValueOperations<String, String> ops = mock(BoundValueOperations.class);
        when(stringRedisTemplate.boundValueOps(anyString())).thenReturn(ops);
        when(ops.get()).thenReturn(redisValue);
        return ops;
    }

    private PayAlipayConfig dbConfig() {
        PayAlipayConfig config = new PayAlipayConfig();
        config.setTenantCode("T001");
        config.setAppId("alipay-app");
        config.setMerchantPrivateKey("private-key");
        config.setAlipayPublicKey("alipay-pub");
        config.setAppPublicKey("app-pub");
        config.setNotifyUrl("https://x.com/notify");
        config.setReturnUrl("https://x.com/return");
        config.setSignType("RSA2");
        config.setCharset("UTF-8");
        config.setIsProd(1);
        return config;
    }

    @Test
    void shouldClearCacheAndPublishTime() {
        BoundValueOperations<String, String> ops = mock(BoundValueOperations.class);
        when(stringRedisTemplate.boundValueOps(anyString())).thenReturn(ops);

        cache.clearCache();

        Mockito.verify(ops).set(anyString());
        Mockito.verify(ops).expire(1, TimeUnit.MINUTES);
    }

    @Test
    void shouldSkipAutoClearWhenCacheTimeNull() {
        cache.autoClear();
    }

    @Test
    void shouldSkipAutoClearWhenRedisValueNull() throws Exception {
        setStatic("CACHE_TIME", System.currentTimeMillis());
        mockRedisOps(null);
        cache.autoClear();
    }

    @Test
    void shouldSkipAutoClearWhenLocalCacheNewer() throws Exception {
        long now = System.currentTimeMillis();
        setStatic("CACHE_TIME", now + 5000);
        mockRedisOps(String.valueOf(now));
        cache.autoClear();
    }

    @Test
    void shouldSkipAutoClearWhenRedisChangeTooOld() throws Exception {
        // 本地缓存仅比 redis 新 500ms（不触发“本地更新”分支），但 redis 时间已超过 1 分钟
        long now = System.currentTimeMillis();
        setStatic("CACHE_TIME", now - 69_500);
        mockRedisOps(String.valueOf(now - 70_000));
        cache.autoClear();
        assertNotNull(getStatic("CACHE_TIME"));
    }

    @Test
    void shouldClearLocalCacheWhenChangedRecently() throws Exception {
        setStatic("CACHE_TIME", System.currentTimeMillis());
        mockRedisOps(String.valueOf(System.currentTimeMillis()));
        cache.autoClear();
        assertEquals(null, getStatic("CACHE_TIME"));
    }

    @Test
    void shouldRejectConfigWhenTenantBlank() {
        try (MockedStatic<IdentityContext> ignored = Mockito.mockStatic(IdentityContext.class)) {
            Mockito.when(IdentityContext.getTenantCode()).thenReturn("");
            assertThrows(ValidationException.class, () -> cache.getConfig());
        }
    }

    @Test
    void shouldRejectConfigWhenConfigMissing() {
        when(payAlipayConfigMapper.selectOneByEntity(any())).thenReturn(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> cache.getConfig("T001"));
        assertEquals("没有找到支付宝配置：tenantCode: T001", ex.getMessage());
    }

    @Test
    void shouldRejectClientWhenTenantBlank() {
        assertThrows(ValidationException.class, () -> cache.getClient(" "));
    }

    @Test
    void shouldInitClientDirectly() {
        when(payAlipayConfigMapper.selectOneByEntity(any())).thenReturn(dbConfig());
        // 直接调用 getClient 触发 init 全路径（未命中缓存的首次访问）
        assertNotNull(cache.getClient("T001"));
    }

    @Test
    void shouldThrowWhenCreateClientFailed() throws Exception {
        when(payAlipayConfigMapper.selectOneByEntity(any())).thenReturn(dbConfig());
        com.alipay.api.AlipayApiException cause = new com.alipay.api.AlipayApiException("create fail");
        AlipayClientCache brokenCache = new AlipayClientCache() {
            @Override
            protected com.alipay.api.AlipayClient createClient(com.alipay.api.AlipayConfig ac)
                throws com.alipay.api.AlipayApiException {
                throw cause;
            }
        };
        org.springframework.test.util.ReflectionTestUtils.setField(brokenCache, "payAlipayConfigMapper", payAlipayConfigMapper);

        assertThrows(RuntimeException.class, () -> brokenCache.getConfig("T001"));
    }

    @Test
    void shouldInitAndCacheConfigAndClientForProd() {
        when(payAlipayConfigMapper.selectOneByEntity(any())).thenReturn(dbConfig());

        PayAlipayConfig config = cache.getConfig("T001");
        assertNotNull(config);
        assertNotNull(cache.getClient("T001"));

        // 第二次走缓存命中分支
        assertNotNull(cache.getConfig("T001"));
        assertNotNull(cache.getClient("T001"));
    }

    @Test
    void shouldInitClientForDevEnvFromIdentity() {
        PayAlipayConfig config = dbConfig();
        config.setIsProd(0);
        when(payAlipayConfigMapper.selectOneByEntity(any())).thenReturn(config);
        try (MockedStatic<IdentityContext> ignored = Mockito.mockStatic(IdentityContext.class)) {
            Mockito.when(IdentityContext.getTenantCode()).thenReturn("T001");
            assertNotNull(cache.getConfig());
            assertNotNull(cache.getClient());
        }
    }

    @Test
    void shouldApplyDefaultsWhenOptionalFieldsBlank() {
        PayAlipayConfig config = dbConfig();
        config.setSignType(null);
        config.setCharset(null);
        config.setIsProd(null);
        when(payAlipayConfigMapper.selectOneByEntity(any())).thenReturn(config);

        PayAlipayConfig result = cache.getConfig("T001");

        assertEquals("RSA2", result.getSignType());
        assertEquals("UTF-8", result.getCharset());
        assertEquals(1, result.getIsProd());
    }

    @Test
    void shouldRejectConfigWhenFieldMissing() {
        String[] requiredFields = {"appId", "merchantPrivateKey", "alipayPublicKey", "appPublicKey", "notifyUrl", "returnUrl"};
        for (String missing : requiredFields) {
            PayAlipayConfig config = dbConfig();
            setNull(config, missing);
            when(payAlipayConfigMapper.selectOneByEntity(any())).thenReturn(config);
            assertThrows(NullPointerException.class, () -> cache.getConfig("T001"));
            resetInMap();
        }
    }

    private void setNull(PayAlipayConfig config, String field) {
        try {
            Field f = PayAlipayConfig.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(config, null);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void resetInMap() {
        try {
            setStatic("CACHE_ALIPAY", new HashMap<String, Object>());
            setStatic("CACHE_CONFIG", new HashMap<String, Object>());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

}
