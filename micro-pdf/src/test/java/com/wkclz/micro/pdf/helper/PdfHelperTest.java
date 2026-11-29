package com.wkclz.micro.pdf.helper;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.pdf.config.PdfConfig;
import com.wkclz.tool.utils.FileUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.thymeleaf.context.Context;
import org.xhtmlrenderer.pdf.ITextFontResolver;
import org.xhtmlrenderer.pdf.ITextRenderer;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * PDF 生成核心单元测试：模板渲染 / JSON Context / 响应输出全部真实执行；
 * pdfRenderer 用 mockStatic(FileUtil) 将输出目录指到 JUnit @TempDir，
 * 成功路径真实生成小型 PDF（无外部资源、无网络），失败路径借助不存在的输出目录触发
 */
class PdfHelperTest {

    @TempDir
    Path tempDir;

    @Test
    void getContextShouldReturnEmptyWhenDataBlank() {
        Context context = PdfHelper.getContext(" ");
        assertTrue(context.getVariableNames().isEmpty());
    }

    @Test
    void getContextShouldParseJsonVariables() {
        Context context = PdfHelper.getContext("{\"name\":\"demo\",\"count\":2}");
        assertEquals("demo", context.getVariable("name"));
        assertEquals(2, context.getVariable("count"));
    }

    @Test
    void getContextShouldRejectNonJsonData() {
        assertThrows(ValidationException.class, () -> PdfHelper.getContext("not-json"));
    }

    @Test
    void thymeleafRendererShouldInjectSimSunFontIntoBody() {
        Context context = PdfHelper.getContext("{\"name\":\"PDF\"}");
        String html = PdfHelper.thymeleafRenderer("<html><body><p th:text=\"${name}\">default</p></body></html>", context);
        assertTrue(html.contains("<body style=\"font-family: SimSun, sans-serif;\">"));
        assertTrue(html.contains("PDF"));
    }

    @Test
    void thymeleafRendererShouldKeepHtmlWithoutBodyTag() {
        String html = PdfHelper.thymeleafRenderer("<div>plain</div>", PdfHelper.getContext(null));
        assertEquals("<div>plain</div>", html);
    }

    @Test
    void isUnixShouldDetectByOsName() {
        String original = System.getProperty("os.name");
        try {
            System.setProperty("os.name", "Linux");
            assertTrue(PdfHelper.isUnix());
            System.setProperty("os.name", "Windows 10");
            assertFalse(PdfHelper.isUnix());
        } finally {
            System.setProperty("os.name", original);
        }
    }

    @Test
    void pdfRendererShouldGeneratePdfAndLogFontError() throws Exception {
        // Linux + 不存在的字体路径：addFont 失败走 catch 日志分支，PDF 仍正常生成
        String original = System.getProperty("os.name");
        PdfConfig config = new PdfConfig();
        config.setSimsunPath("/not-exist/simsun.ttf");
        PdfHelper helper = new PdfHelper();
        ReflectionTestUtils.setField(helper, "pdfConfig", config);
        Path pdfDir = tempDir.resolve("pdf");
        Files.createDirectories(pdfDir);

        try (MockedStatic<FileUtil> fileUtil = Mockito.mockStatic(FileUtil.class)) {
            fileUtil.when(() -> FileUtil.getTempPath("pdf")).thenReturn(pdfDir.toString());
            System.setProperty("os.name", "Linux");

            String pdfPath = helper.pdfRenderer("<html><body><p>hello pdf</p></body></html>");

            assertTrue(Paths.get(pdfPath).toFile().exists());
            assertTrue(Files.readAllBytes(Paths.get(pdfPath)).length > 0);
        } finally {
            System.setProperty("os.name", original);
        }
    }

    @Test
    void pdfRendererShouldCoverFontSuccessAndStreamCloseFailure() {
        // 字体注册成功路径 + 输出流 flush/close 抛 IOException 的兜底分支
        // ITextRenderer 与 FileOutputStream 均 mock 构造：不产生真实文件
        String original = System.getProperty("os.name");
        PdfConfig config = new PdfConfig();
        config.setSimsunPath("/font/simsun.ttf");
        PdfHelper helper = new PdfHelper();
        ReflectionTestUtils.setField(helper, "pdfConfig", config);
        ITextFontResolver fontResolver = Mockito.mock(ITextFontResolver.class);

        try (MockedStatic<FileUtil> fileUtil = Mockito.mockStatic(FileUtil.class);
             MockedConstruction<ITextRenderer> rendererMocks = Mockito.mockConstruction(ITextRenderer.class,
                     (mock, context) -> Mockito.when(mock.getFontResolver()).thenReturn(fontResolver));
             MockedConstruction<FileOutputStream> streamMocks = Mockito.mockConstruction(FileOutputStream.class,
                     (mock, context) -> {
                         Mockito.doThrow(new IOException("flush error")).when(mock).flush();
                         Mockito.doThrow(new IOException("close error")).when(mock).close();
                     })) {
            fileUtil.when(() -> FileUtil.getTempPath("pdf")).thenReturn(tempDir.resolve("pdf3").toString());
            System.setProperty("os.name", "Linux");

            String pdfPath = helper.pdfRenderer("<html><body><p>x</p></body></html>");

            assertTrue(pdfPath.endsWith(".pdf"));
            // 输出流被 mock：不产生真实文件
            assertFalse(Files.exists(tempDir.resolve("pdf3")));
        } finally {
            System.setProperty("os.name", original);
        }
    }

    @Test
    void pdfRendererShouldWrapCreatePdfFailure() {
        // 输出目录不存在：FileOutputStream 打开失败走异常包装分支
        PdfConfig config = new PdfConfig();
        config.setSimsunPath("");
        PdfHelper helper = new PdfHelper();
        ReflectionTestUtils.setField(helper, "pdfConfig", config);

        try (MockedStatic<FileUtil> fileUtil = Mockito.mockStatic(FileUtil.class)) {
            fileUtil.when(() -> FileUtil.getTempPath("pdf")).thenReturn(tempDir.resolve("no-such-dir").toString());

            ValidationException ex = assertThrows(ValidationException.class,
                    () -> helper.pdfRenderer("<html><body><p>x</p></body></html>"));
            assertTrue(ex.getMessage().contains("生成 pdf 失败"));
        }
    }

    @Test
    void pdfResponseShouldWriteFileToResponse() throws Exception {
        Path pdfFile = tempDir.resolve("out.pdf");
        Files.write(pdfFile, "%PDF-1.7".getBytes(StandardCharsets.UTF_8));

        MockHttpServletResponse response = new MockHttpServletResponse();
        PdfHelper.pdfResponse(response, pdfFile.toString(), "demo");

        assertEquals("inline; filename=demo.pdf", response.getHeader("Content-Disposition"));
        assertEquals(MediaType.APPLICATION_PDF_VALUE, response.getContentType());
        assertEquals("%PDF-1.7".length(), response.getContentAsByteArray().length);
    }

    @Test
    void pdfResponseShouldDefaultNameWhenNull() throws Exception {
        Path pdfFile = tempDir.resolve("out2.pdf");
        Files.write(pdfFile, "%PDF-1.7".getBytes(StandardCharsets.UTF_8));

        MockHttpServletResponse response = new MockHttpServletResponse();
        PdfHelper.pdfResponse(response, pdfFile.toString(), null);

        assertTrue(response.getHeader("Content-Disposition").startsWith("inline; filename=pdf_"));
    }

    @Test
    void pdfResponseShouldLogErrorWhenFileMissing() {
        MockHttpServletResponse response = new MockHttpServletResponse();
        // 文件不存在 → IOException 被捕获并记日志，不抛出
        assertDoesNotThrow(() -> PdfHelper.pdfResponse(response, tempDir.resolve("missing.pdf").toString(), "demo"));
    }
}
