package com.wkclz.micro.mask.config;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONPath;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.core.identity.UserIdentity;
import com.wkclz.micro.mask.bean.entity.MdmMaskRule;
import com.wkclz.micro.mask.cache.MaskCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 响应自动脱敏 Advice 单元测试：覆盖类型忽略 / 规则匹配缓存 / 对象与数组 JSONPath 定位 /
 * 三种脱敏方式 / 各解析容错分支
 */
@ExtendWith(MockitoExtension.class)
class MaskResponseAdviceTest {

    @Mock
    private MaskCache maskCache;
    @Mock
    private ServerHttpRequest request;

    private MaskResponseAdvice advice;

    @BeforeEach
    void setUp() {
        advice = new MaskResponseAdvice();
        ReflectionTestUtils.setField(advice, "maskCache", maskCache);
        ReflectionTestUtils.setField(advice, "objectMapper", new ObjectMapper());
        // 清空静态规则匹配缓存，避免用例间串扰
        ReflectionTestUtils.setField(MaskCache.class, "CLEAR_FLAG", Boolean.TRUE);
        MaskResponseAdvice.clearCache();
        ReflectionTestUtils.setField(MaskCache.class, "CLEAR_FLAG", Boolean.FALSE);
    }

    @AfterEach
    void tearDown() {
        IdentityContext.clear();
        ReflectionTestUtils.setField(MaskCache.class, "CLEAR_FLAG", Boolean.FALSE);
    }

    private MdmMaskRule rule(String uri, String jsonPath) {
        MdmMaskRule rule = new MdmMaskRule();
        rule.setRequestMethod("GET");
        rule.setRequestUri(uri);
        rule.setMaskJsonPath(jsonPath);
        return rule;
    }

    private Object write(Object body, String uri) {
        lenient().when(request.getMethod()).thenReturn(HttpMethod.GET);
        lenient().when(request.getURI()).thenReturn(URI.create("http://localhost" + uri));
        return advice.beforeBodyWrite(body, null, null, null, request, null);
    }

    private UserIdentity userIdentity(String userCode) {
        UserIdentity identity = new UserIdentity();
        identity.setUserCode(userCode);
        return identity;
    }

    @Test
    void supportsShouldAlwaysTrue() {
        assertTrue(advice.supports(null, null));
    }

    @Test
    void clearCacheShouldConsumeFlagOnlyOnce() {
        ReflectionTestUtils.setField(MaskCache.class, "CLEAR_FLAG", Boolean.TRUE);
        MaskResponseAdvice.clearCache();
        // 标记被消费后复位，再次触发不再清缓存
        assertFalse(MaskCache.getClearFlag());
    }

    @Test
    void beforeBodyWriteShouldIgnoreBasicTypes() {
        assertNull(write(null, "/a"));
        Integer body = 1;
        assertSame(body, write(body, "/a"));
    }

    @Test
    void beforeBodyWriteShouldSkipWhenNoRuleMatched() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/other", "$.mobile")));
        Map<String, Object> body = Map.of("mobile", "13812340000");

        Object result = write(body, "/api/no-rule");

        // 未命中规则：匿名用户 key 缓存空规则后原样返回
        assertSame(body, result);
    }

    @Test
    void beforeBodyWriteShouldMaskObjectFieldByDefaultRule() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/mask", "$.mobile")));
        IdentityContext.set(userIdentity("U001"), "token");
        Map<String, Object> body = new HashMap<>();
        body.put("mobile", "13812340000");
        body.put("name", "abc");

        Object result = write(body, "/api/mask");

        JSONObject json = assertInstanceOf(JSONObject.class, result);
        assertEquals("138****", json.getString("mobile"));
        assertEquals("abc", json.getString("name"));
    }

    @Test
    void beforeBodyWriteShouldUseCacheOnSecondCall() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/cache", "$.mobile")));
        Map<String, Object> body = new HashMap<>();
        body.put("mobile", "13812340000");

        write(body, "/api/cache");
        Object second = write(body, "/api/cache");

        // 第二次命中本地规则匹配缓存，不再访问 MaskCache
        verify(maskCache, times(1)).getMasks();
        JSONObject json = assertInstanceOf(JSONObject.class, second);
        assertEquals("138****", json.getString("mobile"));
    }

    @Test
    void beforeBodyWriteShouldMaskArrayElements() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/arr", "$[*]")));
        List<String> body = List.of("13812340000", "1381234", "ab");

        Object result = write(body, "/api/arr");

        JSONArray json = assertInstanceOf(JSONArray.class, result);
        // 兜底脱敏三分支：>=8 位、<8 位、<4 位
        assertEquals("138****", json.getString(0));
        assertEquals("1****", json.getString(1));
        assertEquals("***", json.getString(2));
    }

    @Test
    void beforeBodyWriteShouldSkipArrayWhenJsonPathNotWildcard() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/arr2", "$.mobile")));
        List<String> body = List.of("13812340000");

        Object result = write(body, "/api/arr2");

        // 数组响应但 JSONPath 非 $[*] 开头：跳过不处理
        JSONArray json = assertInstanceOf(JSONArray.class, result);
        assertEquals("13812340000", json.getString(0));
    }

    @Test
    void beforeBodyWriteShouldSkipEmptyArrayBody() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/empty-arr", "$[*]")));
        List<String> body = List.of();

        Object result = write(body, "/api/empty-arr");

        assertInstanceOf(JSONArray.class, result);
    }

    @Test
    void beforeBodyWriteShouldHandleMixedArrayElements() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/mixed", "$[*]")));
        List<Object> body = new ArrayList<>();
        body.add(null);
        Map<String, Object> child = new HashMap<>();
        child.put("mobile", "13812340000");
        body.add(child);
        body.add(List.of("13812345678"));

        Object result = write(body, "/api/mixed");

        JSONArray json = assertInstanceOf(JSONArray.class, result);
        // null 元素跳过；对象元素按 $[*] 通配脱敏时 eval 返回值数组为快照，写回被丢弃，元素保持原样；
        // 嵌套数组元素因路径截断为空而保持原样
        assertNull(json.get(0));
        JSONObject unmaskedChild = assertInstanceOf(JSONObject.class, json.get(1));
        assertEquals("13812340000", unmaskedChild.getString("mobile"));
        JSONArray nested = assertInstanceOf(JSONArray.class, json.get(2));
        assertEquals("13812345678", nested.getString(0));
    }

    @Test
    void beforeBodyWriteShouldMaskNestedWildcardPath() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/wild", "$.list[*].mobile")));
        Map<String, Object> child = new HashMap<>();
        child.put("mobile", "13812340000");
        Map<String, Object> body = new HashMap<>();
        body.put("list", List.of(child));

        Object result = write(body, "/api/wild");

        JSONObject json = assertInstanceOf(JSONObject.class, result);
        JSONObject maskedChild = json.getJSONArray("list").getJSONObject(0);
        assertEquals("138****", maskedChild.getString("mobile"));
    }

    @Test
    void beforeBodyWriteShouldKeepWhenWildcardEvalNull() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/wild-null", "$.list[*].mobile")));
        Map<String, Object> body = Map.of("mobile", "13812340000");

        Object result = write(body, "/api/wild-null");

        // 通配路径解析结果为 null：跳过
        JSONObject json = assertInstanceOf(JSONObject.class, result);
        assertEquals("13812340000", json.getString("mobile"));
    }

    @Test
    void beforeBodyWriteShouldWarnWhenWildcardEvalNotArray() {
        // fastjson2 通配路径 eval 实际只返回数组或 null，此处 stub 返回对象以覆盖防御性告警分支
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/warn", "$.a[*].b")));
        Map<String, Object> body = Map.of("a", "scalar");

        Object result;
        try (MockedStatic<JSONPath> jsonPath = mockStatic(JSONPath.class)) {
            jsonPath.when(() -> JSONPath.eval(any(JSONObject.class), anyString())).thenReturn(new JSONObject());
            result = write(body, "/api/warn");
        }

        JSONObject json = assertInstanceOf(JSONObject.class, result);
        assertEquals("scalar", json.getString("a"));
    }

    @Test
    void beforeBodyWriteShouldPrependDollarWhenJsonPathMissing() {
        // JSONPath 缺失 $ 前缀时自动补全后正常脱敏
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/prepend", "list[*].mobile")));
        Map<String, Object> child = new HashMap<>();
        child.put("mobile", "13812340000");
        Map<String, Object> body = new HashMap<>();
        body.put("list", List.of(child));

        Object result = write(body, "/api/prepend");

        JSONObject json = assertInstanceOf(JSONObject.class, result);
        JSONObject maskedChild = json.getJSONArray("list").getJSONObject(0);
        assertEquals("138****", maskedChild.getString("mobile"));
    }

    @Test
    void beforeBodyWriteShouldWarnWhenEvalStillObject() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/obj-warn", "$.a")));
        Map<String, Object> inner = new HashMap<>();
        inner.put("b", "13812340000");
        Map<String, Object> body = new HashMap<>();
        body.put("a", inner);

        Object result = write(body, "/api/obj-warn");

        // 解析结果仍是对象：log.warn 后不脱敏
        JSONObject json = assertInstanceOf(JSONObject.class, result);
        assertEquals("13812340000", json.getJSONObject("a").getString("b"));
    }

    @Test
    void beforeBodyWriteShouldSkipMissingJsonPath() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/miss", "$.notexist")));
        Map<String, Object> body = Map.of("mobile", "13812340000");

        Object result = write(body, "/api/miss");

        JSONObject json = assertInstanceOf(JSONObject.class, result);
        assertEquals("13812340000", json.getString("mobile"));
    }

    @Test
    void beforeBodyWriteShouldSkipBlankJsonPath() {
        // 规则未配置脱敏路径：递归入口直接返回
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/blank", null)));
        Map<String, Object> body = Map.of("mobile", "13812340000");

        Object result = write(body, "/api/blank");

        JSONObject json = assertInstanceOf(JSONObject.class, result);
        assertEquals("13812340000", json.getString("mobile"));
    }

    @Test
    void beforeBodyWriteShouldReturnOriginalWhenNotJsonObjectOrArray() {
        when(maskCache.getMasks()).thenReturn(List.of(rule("/api/str", "$.a")));
        String body = "plain";

        Object result = write(body, "/api/str");

        // 序列化结果既非对象也非数组：原样返回
        assertSame(body, result);
    }

    @Test
    void beforeBodyWriteShouldReturnOriginalWhenMaskFailed() {
        // 非法正则触发脱敏异常，返回原始响应
        MdmMaskRule badRule = rule("/api/fail", "$.mobile");
        badRule.setMaskRuleRegular("([unclosed");
        when(maskCache.getMasks()).thenReturn(List.of(badRule));
        Map<String, Object> body = new HashMap<>();
        body.put("mobile", "13812340000");

        Object result = write(body, "/api/fail");

        assertSame(body, result);
    }

    @Test
    void maskByStringShouldPreferRegularThenScriptThenDefault() {
        MdmMaskRule regular = new MdmMaskRule();
        regular.setMaskRuleRegular("\\d{4}");
        assertEquals("********000", MaskResponseAdvice.maskByString("13812340000", regular));

        // 正则无命中时原样返回
        MdmMaskRule noMatch = new MdmMaskRule();
        noMatch.setMaskRuleRegular("\\d{20}");
        assertEquals("13812340000", MaskResponseAdvice.maskByString("13812340000", noMatch));

        MdmMaskRule script = new MdmMaskRule();
        script.setMaskRuleScript("function mask(s){return s.substring(0,3)+'****';}");
        assertEquals("138****", MaskResponseAdvice.maskByString("13812340000", script));

        MdmMaskRule none = new MdmMaskRule();
        assertEquals("138****", MaskResponseAdvice.maskByString("13812340000", none));
        assertEquals("***", MaskResponseAdvice.maskByString("ab", none));
        assertEquals("1****", MaskResponseAdvice.maskByString("1381234", none));
    }

}
