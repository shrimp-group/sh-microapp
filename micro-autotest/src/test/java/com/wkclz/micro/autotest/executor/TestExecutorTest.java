package com.wkclz.micro.autotest.executor;

import com.wkclz.micro.autotest.bean.dto.TestCaseResult;
import com.wkclz.micro.autotest.bean.dto.TestReport;
import com.wkclz.micro.autotest.fixture.ExecConfig;
import com.wkclz.micro.autotest.fixture.FixtureApp;
import com.wkclz.micro.autotest.mock.MockHelper;
import com.wkclz.micro.autotest.scanner.ApiScanner;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * TestExecutor 单元测试：真实 ApiScanner 扫描 fixture 包 + AnnotationConfigWebApplicationContext
 * 构建 MockMvc，覆盖无参/带包路径执行、各 HTTP 方法、RequestBody/RequestParam/PathVariable/
 * GET 对象展开、POST 裸对象 JSON、4xx/5xx 统计与异常兜底
 */
@ExtendWith(MockitoExtension.class)
class TestExecutorTest {

    @Mock
    private ApplicationContext applicationContext;

    private TestExecutor executor;
    private AnnotationConfigWebApplicationContext webContext;

    @BeforeEach
    void setUp() {
        webContext = new AnnotationConfigWebApplicationContext();
        webContext.setServletContext(new MockServletContext());
        webContext.register(ExecConfig.class);
        webContext.refresh();

        ApiScanner scanner = new ApiScanner();
        ReflectionTestUtils.setField(scanner, "applicationContext", applicationContext);

        executor = new TestExecutor();
        ReflectionTestUtils.setField(executor, "apiScanner", scanner);
        ReflectionTestUtils.setField(executor, "mockHelper", new MockHelper(applicationContext));
        ReflectionTestUtils.setField(executor, "webApplicationContext", webContext);
    }

    @AfterEach
    void tearDown() {
        webContext.close();
    }

    private Map<String, TestCaseResult> resultsByUri(TestReport report) {
        return report.getResults().stream()
            .collect(Collectors.toMap(TestCaseResult::getUri, Function.identity(), (a, b) -> a));
    }

    private void assertExecReport(TestReport report) {
        assertNotNull(report.getStartTime());
        assertNotNull(report.getEndTime());
        assertEquals(report.getResults().size(), report.getTotalApiCount());
        assertTrue(report.getTotalApiCount() >= 24);

        Map<String, TestCaseResult> byUri = resultsByUri(report);
        assertTrue(byUri.get("/exec/get").isSuccess());
        assertEquals(200, byUri.get("/exec/get").getHttpStatus());
        assertTrue(byUri.get("/exec/post").isSuccess());
        assertTrue(byUri.get("/exec/post").getRequestBody().contains("name"));
        assertTrue(byUri.get("/exec/put").isSuccess());
        assertTrue(byUri.get("/exec/delete").isSuccess());
        assertTrue(byUri.get("/exec/reqParam").isSuccess());
        // 路径变量占位符未展开，MockMvc 构造请求时抛错，结果记为失败（errorMessage 兜底分支）
        TestCaseResult pathVarResult = byUri.get("/exec/pathVar/{id}");
        assertFalse(pathVarResult.isSuccess());
        assertNotNull(pathVarResult.getErrorMessage());
        assertTrue(byUri.get("/exec/getBean").isSuccess());
        assertTrue(byUri.get("/exec/postBean").isSuccess());

        assertFalse(byUri.get("/exec/fail").isSuccess());
        assertEquals(404, byUri.get("/exec/fail").getHttpStatus());
        assertFalse(byUri.get("/exec/error").isSuccess());
        assertEquals(500, byUri.get("/exec/error").getHttpStatus());
        assertFalse(byUri.get("/exec/reqParamNullable").isSuccess());
        assertFalse(byUri.get("/exec/boom").isSuccess());
        assertNotNull(byUri.get("/exec/boom").getErrorMessage());
        assertEquals(0, byUri.get("/exec/boom").getCostTimeMs());

        // 仅 ExecController 注册在执行上下文中：7 个 2xx 成功，扫描类接口在执行上下文中 404 计 fail
        assertTrue(report.getSuccessCount() >= 7);
        assertTrue(report.getFailCount() >= 2);
        assertTrue(report.getErrorCount() >= 1);
        assertTrue(report.getTotalCostTimeMs() >= 0);
    }

    @Test
    void executeShouldScanDefaultPackageAndRunApis() {
        when(applicationContext.getBeansWithAnnotation(SpringBootApplication.class))
            .thenReturn(Map.of("app", new FixtureApp()));

        assertExecReport(executor.execute());
    }

    @Test
    void executeWithPackagePathShouldRunScannedApis() {
        assertExecReport(executor.execute("com.wkclz.micro.autotest.fixture"));
    }

    @Test
    void executeApisShouldReturnEmptySummaryForEmptyList() {
        TestReport report = executor.executeApis(List.of());

        assertEquals(0, report.getTotalApiCount());
        assertEquals(0, report.getSuccessCount());
        assertEquals(0, report.getFailCount());
        assertEquals(0, report.getErrorCount());
        assertEquals(0, report.getResults().size());
        assertEquals(0, report.getTotalCostTimeMs());
    }
}
