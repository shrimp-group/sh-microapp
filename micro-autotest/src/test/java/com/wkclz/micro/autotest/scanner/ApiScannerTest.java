package com.wkclz.micro.autotest.scanner;

import com.wkclz.micro.autotest.bean.dto.ApiInfo;
import com.wkclz.micro.autotest.fixture.FixtureApp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * ApiScanner 单元测试：覆盖默认包探测（SpringBootApplication 命中/兜底）、全量映射注解解析、
 * URI 与前缀规范化、@Schema 描述、@Router 模块归属与描述覆盖、反射兜底异常分支
 */
@ExtendWith(MockitoExtension.class)
class ApiScannerTest {

    @Mock
    private ApplicationContext applicationContext;

    @InjectMocks
    private ApiScanner apiScanner;

    private Map<String, ApiInfo> scanFixturePackageByUri() {
        List<ApiInfo> apis = apiScanner.scan("com.wkclz.micro.autotest.fixture");
        return apis.stream().collect(Collectors.toMap(ApiInfo::getUri, Function.identity(), (a, b) -> a));
    }

    @Test
    void scanShouldParseAllMappingAnnotations() {
        Map<String, ApiInfo> byUri = scanFixturePackageByUri();

        assertEquals("GET", byUri.get("/scan/get").getMethod());
        assertEquals("POST", byUri.get("/scan/post").getMethod());
        assertEquals("PUT", byUri.get("/scan/put").getMethod());
        assertEquals("DELETE", byUri.get("/scan/delete").getMethod());
        assertEquals("POST", byUri.get("/scan/reqMethod").getMethod());
        assertEquals("GET", byUri.get("/scan/reqDefault").getMethod());
        assertEquals("GET", byUri.get("/scan/noSlash").getMethod());
        assertEquals("/scan/withSchema", byUri.get("/scan/withSchema").getUri());
        assertTrue(byUri.size() >= 24);
    }

    @Test
    void scanShouldNormalizePrefixAndUri() {
        Map<String, ApiInfo> byUri = scanFixturePackageByUri();

        // 前缀缺省/为空 → 无前缀
        assertNotNull(byUri.get("/plain"));
        assertNotNull(byUri.get("/z"));
        // 前缀补起始斜杠、去尾部斜杠
        assertNotNull(byUri.get("/slash/x"));
        assertNotNull(byUri.get("/trail/y"));
        // URI 补起始斜杠
        assertNotNull(byUri.get("/scan/noSlash"));
        // 无映射方法与无 value 的 GetMapping 不产生 ApiInfo
        assertFalse(byUri.containsKey("noMapping"));
    }

    @Test
    void scanShouldApplySchemaAndRouterDescAndModule() {
        Map<String, ApiInfo> byUri = scanFixturePackageByUri();

        // 方法级 @Schema 描述
        assertEquals("schema desc", byUri.get("/scan/withSchema").getDesc());
        // @Router 常量字段按 URI 匹配覆盖描述（命中/未命中两种字段均被遍历）
        assertEquals("scan get desc", byUri.get("/scan/get").getDesc());
        // @Router 模块归属（controllers 包与 router 包一致）
        assertNotNull(byUri.get("/scan/get").getModule());
        assertEquals("com.wkclz.micro.autotest.fixture.ScanController",
            byUri.get("/scan/get").getControllerClass().getName());
        assertNotNull(byUri.get("/scan/get").getReturnType());
    }

    @Test
    void scanShouldReturnEmptyDescWhenRouterPackageAbsent() {
        List<ApiInfo> apis = apiScanner.scan("com.wkclz.micro.autotest.fixture.solo");
        assertEquals(1, apis.size());
        assertEquals("/solo/only", apis.get(0).getUri());
        assertNull(apis.get(0).getDesc());
        assertNull(apis.get(0).getModule());
    }

    @Test
    void scanShouldUseSpringBootApplicationPackageAsDefault() {
        when(applicationContext.getBeansWithAnnotation(SpringBootApplication.class))
            .thenReturn(Map.of("app", new FixtureApp()));

        List<ApiInfo> apis = apiScanner.scan();

        assertFalse(apis.isEmpty());
        assertTrue(apis.stream().anyMatch(api -> "/scan/get".equals(api.getUri())));
    }

    @Test
    void scanShouldFallbackToOwnPackagePrefixWhenNoApplicationBean() {
        when(applicationContext.getBeansWithAnnotation(SpringBootApplication.class))
            .thenReturn(Map.of());

        // 空白包路径触发兜底包（自身包前两段 com.wkclz），classpath 全量扫描不抛异常即可
        List<ApiInfo> apis = apiScanner.scan("  ");
        assertNotNull(apis);
    }
}
