package com.wkclz.micro.pay.cache;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.pay.bean.entity.PayWxpayConfig;
import com.wkclz.micro.pay.mapper.PayWxpayConfigMapper;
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
 * 微信支付客户端缓存单元测试（Redis 与 Mapper 全部 mock）
 */
@ExtendWith(MockitoExtension.class)
class WxpayClientCacheTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private PayWxpayConfigMapper payWxpayConfigMapper;

    @InjectMocks
    private WxpayClientCache cache;

    @SuppressWarnings("unchecked")
    private static void setStatic(String name, Object value) throws Exception {
        Field field = WxpayClientCache.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    private static Object getStatic(String name) throws Exception {
        Field field = WxpayClientCache.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    @AfterEach
    void resetStaticCache() throws Exception {
        setStatic("CACHE_TIME", null);
        setStatic("CACHE_WXPAY", new HashMap<String, Object>());
        setStatic("CACHE_CONFIG", new HashMap<String, Object>());
    }

    @SuppressWarnings("unchecked")
    private BoundValueOperations<String, String> mockRedisOps(String redisValue) {
        BoundValueOperations<String, String> ops = mock(BoundValueOperations.class);
        when(stringRedisTemplate.boundValueOps(anyString())).thenReturn(ops);
        when(ops.get()).thenReturn(redisValue);
        return ops;
    }

    private PayWxpayConfig dbConfig() {
        PayWxpayConfig config = new PayWxpayConfig();
        config.setTenantCode("T001");
        config.setAppId("wx-app");
        config.setMchId("mch");
        config.setMchV3Key("v3key");
        config.setNotifyUrl("https://x.com/{tenantCode}/{appid}/notify");
        config.setReturnUrl("https://x.com/return");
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
        // 未触发清理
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
            Mockito.when(IdentityContext.getTenantCode()).thenReturn(" ");
            assertThrows(ValidationException.class, () -> cache.getConfig());
        }
    }

    @Test
    void shouldRejectConfigWhenConfigMissing() {
        when(payWxpayConfigMapper.selectOneByEntity(any())).thenReturn(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> cache.getConfig("T001"));
        assertEquals("没有找到微信支付配置：tenantCode: T001", ex.getMessage());
    }

    @Test
    void shouldRejectClientWhenTenantBlank() {
        assertThrows(ValidationException.class, () -> cache.getClient(" "));
    }

    @Test
    void shouldInitClientDirectly() {
        when(payWxpayConfigMapper.selectOneByEntity(any())).thenReturn(dbConfig());
        // 直接调用 getClient 触发 init 全路径（未命中缓存的首次访问）
        assertNotNull(cache.getClient("T001"));
    }

    @Test
    void shouldInitAndCacheConfigAndClient() {
        when(payWxpayConfigMapper.selectOneByEntity(any())).thenReturn(dbConfig());

        PayWxpayConfig config = cache.getConfig("T001");
        assertNotNull(config);
        assertEquals("wx-app", config.getAppId());
        assertNotNull(cache.getClient("T001"));

        // 第二次走缓存命中分支
        assertNotNull(cache.getConfig("T001"));
        assertNotNull(cache.getClient("T001"));
    }

    @Test
    void shouldInitConfigFromIdentity() {
        when(payWxpayConfigMapper.selectOneByEntity(any())).thenReturn(dbConfig());
        try (MockedStatic<IdentityContext> ignored = Mockito.mockStatic(IdentityContext.class)) {
            Mockito.when(IdentityContext.getTenantCode()).thenReturn("T001");
            assertNotNull(cache.getConfig());
            assertNotNull(cache.getClient());
        }
    }

    @Test
    void shouldInitConfigWithPemCertificate() {
        PayWxpayConfig config = dbConfig();
        config.setApiclientKey("pem-key-content");
        config.setApiclientCert("pem-cert-content");
        config.setMchCertSerialNo("serial-1");
        when(payWxpayConfigMapper.selectOneByEntity(any())).thenReturn(config);

        assertNotNull(cache.getConfig("T001"));
        assertNotNull(cache.getClient("T001"));
    }

    @Test
    void shouldRejectConfigWhenFieldMissing() {
        // 逐字段缺失场景：check 抛 NPE
        String[] requiredFields = {"appId", "mchId", "mchV3Key", "notifyUrl", "returnUrl"};
        for (String missing : requiredFields) {
            PayWxpayConfig config = dbConfig();
            setNull(config, missing);
            when(payWxpayConfigMapper.selectOneByEntity(any())).thenReturn(config);
            assertThrows(NullPointerException.class, () -> cache.getConfig("T001"));
            resetInMap();
        }
    }

    private void setNull(PayWxpayConfig config, String field) {
        try {
            Field f = PayWxpayConfig.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(config, null);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void resetInMap() {
        try {
            setStatic("CACHE_WXPAY", new HashMap<String, Object>());
            setStatic("CACHE_CONFIG", new HashMap<String, Object>());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

}
