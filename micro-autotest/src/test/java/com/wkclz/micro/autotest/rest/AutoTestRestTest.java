package com.wkclz.micro.autotest.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.autotest.bean.dto.ApiInfo;
import com.wkclz.micro.autotest.bean.dto.TestReport;
import com.wkclz.micro.autotest.bean.req.ApiListReq;
import com.wkclz.micro.autotest.bean.req.RunReq;
import com.wkclz.micro.autotest.executor.TestExecutor;
import com.wkclz.micro.autotest.report.ReportGenerator;
import com.wkclz.micro.autotest.scanner.ApiScanner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AutoTestRest 单元测试：参数转发、reportDir 落盘开关、latestReport 缓存命中/未命中、
 * MD/HTML 报告兜底与委托
 */
@ExtendWith(MockitoExtension.class)
class AutoTestRestTest {

    @Mock
    private ApiScanner apiScanner;

    @Mock
    private TestExecutor testExecutor;

    @Mock
    private ReportGenerator reportGenerator;

    @InjectMocks
    private AutoTestRest autoTestRest;

    @Test
    void apiListShouldForwardPackagePathAndWrapResp() {
        ApiListReq req = new ApiListReq();
        req.setPackagePath("com.example");
        when(apiScanner.scan("com.example")).thenReturn(List.of(new ApiInfo()));

        R<List<ApiInfo>> result = autoTestRest.apiList(req);

        assertEquals(1, result.getData().size());
        verify(apiScanner).scan("com.example");
    }

    @Test
    void runShouldKeepReportInMemoryWhenReportDirAbsent() {
        RunReq req = new RunReq();
        req.setPackagePath("com.example");
        TestReport report = new TestReport();
        when(testExecutor.execute("com.example")).thenReturn(report);

        R<TestReport> result = autoTestRest.run(req);

        assertSame(report, result.getData());
        verify(reportGenerator, never()).saveReport(any(), anyString());
        assertSame(report, ReflectionTestUtils.getField(autoTestRest, "latestReport"));
    }

    @Test
    void runShouldSaveReportWhenReportDirPresent() {
        RunReq req = new RunReq();
        req.setPackagePath("com.example");
        req.setReportDir("target/report");
        TestReport report = new TestReport();
        when(testExecutor.execute("com.example")).thenReturn(report);

        R<TestReport> result = autoTestRest.run(req);

        assertSame(report, result.getData());
        verify(reportGenerator).saveReport(report, "target/report");
    }

    @Test
    void reportShouldReturnErrorBeforeAnyRun() {
        ReflectionTestUtils.setField(autoTestRest, "latestReport", null);

        R<TestReport> result = autoTestRest.report();

        assertNull(result.getData());
    }

    @Test
    void reportShouldReturnLatestReportAfterRun() {
        TestReport report = new TestReport();
        ReflectionTestUtils.setField(autoTestRest, "latestReport", report);

        R<TestReport> result = autoTestRest.report();

        assertSame(report, result.getData());
    }

    @Test
    void reportMdShouldFallbackWhenNoReportAvailable() {
        ReflectionTestUtils.setField(autoTestRest, "latestReport", null);

        assertEquals("# No Report\n\nPlease run tests first.", autoTestRest.reportMd());
    }

    @Test
    void reportMdShouldDelegateToGenerator() {
        TestReport report = new TestReport();
        ReflectionTestUtils.setField(autoTestRest, "latestReport", report);
        when(reportGenerator.generateMd(report)).thenReturn("# md");

        assertEquals("# md", autoTestRest.reportMd());
    }

    @Test
    void reportHtmlShouldFallbackWhenNoReportAvailable() {
        ReflectionTestUtils.setField(autoTestRest, "latestReport", null);

        assertEquals("<html><body><h1>No Report</h1><p>Please run tests first.</p></body></html>",
            autoTestRest.reportHtml());
    }

    @Test
    void reportHtmlShouldDelegateToGenerator() {
        TestReport report = new TestReport();
        ReflectionTestUtils.setField(autoTestRest, "latestReport", report);
        when(reportGenerator.generateHtml(report)).thenReturn("<html>html</html>");

        assertEquals("<html>html</html>", autoTestRest.reportHtml());
    }
}
