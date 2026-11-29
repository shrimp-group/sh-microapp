package com.wkclz.micro.autotest.report;

import com.wkclz.micro.autotest.bean.dto.TestCaseResult;
import com.wkclz.micro.autotest.bean.dto.TestReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ReportGenerator 单元测试：MD/HTML 报告全部分支（空报告/null 时间/null 字段/失败详情/
 * 长 Body 截断）与 saveReport 落盘、null 开始时间兜底、目录为文件时的异常兜底
 */
class ReportGeneratorTest {

    private final ReportGenerator generator = new ReportGenerator();

    private TestCaseResult successResult() {
        TestCaseResult result = new TestCaseResult();
        result.setUri("/exec/get");
        result.setMethod("GET");
        result.setDesc("get desc");
        result.setModule("micro-autotest");
        result.setSuccess(true);
        result.setHttpStatus(200);
        result.setCostTimeMs(5L);
        return result;
    }

    private TestCaseResult failedResult() {
        TestCaseResult result = new TestCaseResult();
        result.setUri("/exec/boom");
        result.setMethod("POST");
        result.setDesc("boom desc");
        result.setModule("micro-autotest");
        result.setSuccess(false);
        result.setHttpStatus(500);
        result.setCostTimeMs(3L);
        result.setRequestBody("{\"name\":\"v\"}");
        result.setResponseBody("response body");
        result.setErrorMessage("boom");
        return result;
    }

    private TestReport fullReport() {
        TestReport report = new TestReport();
        report.setStartTime(LocalDateTime.of(2026, 1, 1, 10, 0, 0));
        report.setEndTime(LocalDateTime.of(2026, 1, 1, 10, 0, 1));
        report.setTotalCostTimeMs(8L);
        report.setTotalApiCount(2);
        report.setSuccessCount(1);
        report.setFailCount(0);
        report.setErrorCount(1);
        report.setResults(List.of(successResult(), failedResult()));
        return report;
    }

    @Test
    void generateMdShouldRenderSummaryAndFailureDetails() {
        String md = generator.generateMd(fullReport());

        assertTrue(md.contains("# AutoTest Report"));
        assertTrue(md.contains("| Start Time | 2026-01-01 10:00:00 |"));
        assertTrue(md.contains("| Success Rate | 50.0% |"));
        assertTrue(md.contains("| PASS |"));
        assertTrue(md.contains("| FAIL |"));
        assertTrue(md.contains("### POST /exec/boom"));
        assertTrue(md.contains("- **Description**: boom desc"));
        assertTrue(md.contains("- **Request Body**: {\"name\":\"v\"}"));
        assertTrue(md.contains("- **Error**: boom"));
        assertTrue(md.contains("- **Response Body**: response body"));
    }

    @Test
    void generateMdShouldRenderDashForNullFieldsAndZeroRate() {
        TestCaseResult failed = new TestCaseResult();
        failed.setUri("/exec/x");
        failed.setMethod("GET");
        failed.setSuccess(false);
        failed.setHttpStatus(404);
        TestReport report = new TestReport();
        report.setTotalApiCount(1);
        report.setSuccessCount(0);
        report.setResults(List.of(failed));

        String md = generator.generateMd(report);

        assertTrue(md.contains("| Start Time | - |"));
        assertTrue(md.contains("| End Time | - |"));
        assertTrue(md.contains("| Success Rate | 0.0% |"));
        assertTrue(md.contains("| - |"));
        assertTrue(md.contains("### GET /exec/x"));
        assertFalse(md.contains("- **Description**:"));
        assertFalse(md.contains("- **Request Body**:"));
        assertFalse(md.contains("- **Error**:"));
        assertFalse(md.contains("- **Response Body**:"));
    }

    @Test
    void generateMdShouldHandleNullResults() {
        String md = generator.generateMd(new TestReport());
        assertTrue(md.contains("# AutoTest Report"));
        assertFalse(md.contains("### "));
    }

    @Test
    void generateHtmlShouldRenderSummaryAndTruncateLongBody() {
        TestCaseResult longBody = failedResult();
        longBody.setResponseBody("x".repeat(600));
        TestReport report = fullReport();
        report.setResults(List.of(successResult(), longBody));

        String html = generator.generateHtml(report);

        assertTrue(html.contains("<title>AutoTest Report</title>"));
        assertTrue(html.contains("<span class=\"method GET\">GET</span>"));
        assertTrue(html.contains("<span class=\"method POST\">POST</span>"));
        assertTrue(html.contains("badge pass"));
        assertTrue(html.contains("badge fail"));
        assertTrue(html.contains("<strong>Error:</strong> <code>boom</code>"));
        // 超长响应体截断为 500 字符 + ...
        assertTrue(html.contains("xxx..."));
        assertFalse(html.contains("x".repeat(600)));
    }

    @Test
    void generateHtmlShouldRenderDashAndSkipNullFields() {
        TestCaseResult failed = new TestCaseResult();
        failed.setUri("/exec/y");
        failed.setMethod("DELETE");
        failed.setSuccess(false);
        failed.setHttpStatus(404);
        failed.setResponseBody("short body");
        TestReport report = new TestReport();
        report.setResults(List.of(failed));

        String html = generator.generateHtml(report);

        assertTrue(html.contains("<td>-</td>"));
        assertTrue(html.contains("<strong>Response:</strong> <code>short body</code>"));
        assertFalse(html.contains("<strong>Description:</strong>"));
        assertFalse(html.contains("<strong>Error:</strong>"));
    }

    @Test
    void generateHtmlShouldRenderZeroRateAndNoDetailSectionWhenAllPassed() {
        TestReport report = new TestReport();
        report.setResults(List.of(successResult()));

        String html = generator.generateHtml(report);

        assertTrue(html.contains("<h1>AutoTest Report</h1>"));
        assertTrue(html.contains("<div class=\"label\">Success Rate</div><div class=\"value\">0.0%</div>"));
        assertTrue(html.contains("badge pass"));
        assertFalse(html.contains("<div class=\"detail-section\">"));
    }

    @Test
    void saveReportShouldWriteMdAndHtmlFiles(@TempDir Path tempDir) throws IOException {
        generator.saveReport(fullReport(), tempDir.toString());

        try (Stream<Path> files = Files.list(tempDir)) {
            List<String> names = files.map(Path::getFileName).map(Path::toString).toList();
            assertEquals(2, names.size());
            assertTrue(names.stream().anyMatch(name -> name.startsWith("autotest_report_20260101_100000") && name.endsWith(".md")));
            assertTrue(names.stream().anyMatch(name -> name.startsWith("autotest_report_20260101_100000") && name.endsWith(".html")));
        }
    }

    @Test
    void saveReportShouldFallBackToTimestampWhenStartTimeNull(@TempDir Path tempDir) throws IOException {
        generator.saveReport(new TestReport(), tempDir.toString());

        try (Stream<Path> files = Files.list(tempDir)) {
            List<String> names = files.map(Path::getFileName).map(Path::toString).toList();
            assertEquals(2, names.size());
            assertTrue(names.stream().anyMatch(name -> name.matches("autotest_report_\\d+\\.md")));
            assertTrue(names.stream().anyMatch(name -> name.matches("autotest_report_\\d+\\.html")));
        }
    }

    @Test
    void saveReportShouldLogErrorWhenDirPathIsFile(@TempDir Path tempDir) throws IOException {
        Path occupied = tempDir.resolve("occupied.txt");
        Files.writeString(occupied, "content");

        // 目标路径为已存在文件时 createDirectories 抛 IOException，方法内部兜底不外抛
        generator.saveReport(fullReport(), occupied.toString());
    }
}
