package com.wkclz.micro.report.helper;

import com.wkclz.core.exception.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 报表 Excel 导出单元测试
 * 正常路径使用 MockHttpServletResponse（内存写出），异常路径 mock 输出流抛 IOException
 */
@ExtendWith(MockitoExtension.class)
class ReportExportHelperTest {

    @InjectMocks
    private ReportExportHelper reportExportHelper;

    @Test
    void exportShouldRejectBlankHeaders() {
        ValidationException ex1 = assertThrows(ValidationException.class,
            () -> reportExportHelper.export(new MockHttpServletResponse(), null, null, "file"));
        assertEquals("导出表头不能为空", ex1.getMessage());

        ValidationException ex2 = assertThrows(ValidationException.class,
            () -> reportExportHelper.export(new MockHttpServletResponse(), null, new LinkedHashMap<>(), "file"));
        assertEquals("导出表头不能为空", ex2.getMessage());
    }

    @Test
    void exportShouldWriteExcelToResponse() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        LinkedHashMap<String, String> headers = new LinkedHashMap<>();
        headers.put("userName", "用户名");
        headers.put("age", "年龄");

        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        row.put("userName", "tom");
        row.put("age", null);
        row.put("extra", "ignored");

        reportExportHelper.export(response, List.of(row), headers, "报表导出");

        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet;charset=utf-8", response.getContentType());
        assertTrue(response.getHeader("Content-Disposition").startsWith("attachment;filename="));
    }

    @Test
    void exportShouldHandleNullData() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        LinkedHashMap<String, String> headers = new LinkedHashMap<>();
        headers.put("userName", "用户名");

        // data 为 null 仍输出仅含表头的 Excel
        reportExportHelper.export(response, null, headers, "empty");

        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet;charset=utf-8", response.getContentType());
    }

    @Test
    void exportShouldWrapIOException() throws IOException {
        // getOutputStream 抛 IOException，覆盖异常分支
        MockHttpServletResponse response = mock(MockHttpServletResponse.class);
        when(response.getOutputStream()).thenThrow(new IOException("stream broken"));

        LinkedHashMap<String, String> headers = new LinkedHashMap<>();
        headers.put("userName", "用户名");

        RuntimeException ex = assertThrows(RuntimeException.class,
            () -> reportExportHelper.export(response, null, headers, "broken"));

        assertTrue(ex.getMessage().contains("报表导出失败"));
    }

}
