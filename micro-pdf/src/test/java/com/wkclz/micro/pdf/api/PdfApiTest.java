package com.wkclz.micro.pdf.api;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.pdf.bean.entity.MdmPdfTemplate;
import com.wkclz.micro.pdf.cache.PdfTemplateCache;
import com.wkclz.micro.pdf.helper.PdfHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * PDF 对外 API 单元测试：mock 缓存与渲染出口，模板查找 / 渲染链路与响应输出真实执行
 */
@ExtendWith(MockitoExtension.class)
class PdfApiTest {

    @Mock
    private PdfHelper pdfHelper;
    @Mock
    private PdfTemplateCache pdfTemplateCache;

    @InjectMocks
    private PdfApi pdfApi;

    @TempDir
    Path tempDir;

    @Test
    void writePdfShouldRenderTemplateAndGeneratePdf() throws Exception {
        MdmPdfTemplate template = new MdmPdfTemplate();
        template.setTemplateCode("T001");
        template.setTemplateContext("<html><body><p th:text=\"${name}\">x</p></body></html>");
        when(pdfTemplateCache.getPdfTemplate("T001")).thenReturn(template);
        Path pdfFile = tempDir.resolve("api.pdf");
        Files.write(pdfFile, "%PDF-1.7".getBytes(StandardCharsets.UTF_8));
        when(pdfHelper.pdfRenderer(anyString())).thenReturn(pdfFile.toString());

        String pdfPath = pdfApi.writePdf("T001", "{\"name\":\"demo\"}");

        assertEquals(pdfFile.toString(), pdfPath);
    }

    @Test
    void writePdfShouldRejectUnknownTemplateCode() {
        when(pdfTemplateCache.getPdfTemplate("T404")).thenReturn(null);

        assertThrows(ValidationException.class, () -> pdfApi.writePdf("T404", "{}"));
    }

    @Test
    void writePdfShouldRejectBlankTemplateContext() {
        MdmPdfTemplate template = new MdmPdfTemplate();
        template.setTemplateCode("T001");
        when(pdfTemplateCache.getPdfTemplate("T001")).thenReturn(template);

        assertThrows(ValidationException.class, () -> pdfApi.writePdf("T001", "{}"));
    }

    @Test
    void writePdfShouldRejectInvalidJsonData() {
        MdmPdfTemplate template = new MdmPdfTemplate();
        template.setTemplateCode("T001");
        template.setTemplateContext("<html><body>x</body></html>");
        when(pdfTemplateCache.getPdfTemplate("T001")).thenReturn(template);

        assertThrows(ValidationException.class, () -> pdfApi.writePdf("T001", "not-json"));
    }

    @Test
    void responsePdfShouldWriteToServletResponse() throws Exception {
        MdmPdfTemplate template = new MdmPdfTemplate();
        template.setTemplateCode("T001");
        template.setTemplateContext("<html><body><p>demo</p></body></html>");
        when(pdfTemplateCache.getPdfTemplate("T001")).thenReturn(template);
        Path pdfFile = tempDir.resolve("resp.pdf");
        Files.write(pdfFile, "%PDF-1.7".getBytes(StandardCharsets.UTF_8));
        when(pdfHelper.pdfRenderer(anyString())).thenReturn(pdfFile.toString());

        MockHttpServletResponse response = new MockHttpServletResponse();
        pdfApi.responsePdf("T001", "{\"name\":\"demo\"}", response);

        assertEquals(MediaType.APPLICATION_PDF_VALUE, response.getContentType());
        assertTrue(response.getHeader("Content-Disposition").startsWith("inline; filename=pdf_"));
    }
}
