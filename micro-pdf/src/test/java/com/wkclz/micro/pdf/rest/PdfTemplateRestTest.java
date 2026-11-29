package com.wkclz.micro.pdf.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.pdf.bean.entity.MdmPdfTemplate;
import com.wkclz.micro.pdf.bean.req.PdfTemplateCreateReq;
import com.wkclz.micro.pdf.bean.req.PdfTemplateInfoReq;
import com.wkclz.micro.pdf.bean.req.PdfTemplateMockReq;
import com.wkclz.micro.pdf.bean.req.PdfTemplatePageReq;
import com.wkclz.micro.pdf.bean.req.PdfTemplateRemoveReq;
import com.wkclz.micro.pdf.bean.req.PdfTemplateUpdateReq;
import com.wkclz.micro.pdf.bean.resp.PdfTemplateInfoResp;
import com.wkclz.micro.pdf.bean.resp.PdfTemplatePageResp;
import com.wkclz.micro.pdf.helper.PdfHelper;
import com.wkclz.micro.pdf.service.MdmPdfTemplateService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * PDF 模板 REST 层单元测试：mock Service 与 PdfHelper 实例方法，
 * 验证参数转发、Resp 组装与 Mock 预览响应输出（静态渲染/响应方法真实执行）
 */
@ExtendWith(MockitoExtension.class)
class PdfTemplateRestTest {

    @Mock
    private PdfHelper pdfHelper;
    @Mock
    private MdmPdfTemplateService mdmPdfTemplateService;

    @InjectMocks
    private PdfTemplateRest rest;

    @TempDir
    Path tempDir;

    @Test
    void pdfTemplatePageShouldConvertRecords() {
        MdmPdfTemplate template = new MdmPdfTemplate();
        template.setTemplateCode("T001");
        template.setTemplateName("订单 PDF");
        PageData<MdmPdfTemplate> page = PageData.of(List.of(template), 1L, 1L, 10L);
        when(mdmPdfTemplateService.getPdfTemplatePage(any(MdmPdfTemplate.class))).thenReturn(page);

        R<PageData<PdfTemplatePageResp>> result = rest.pdfTemplatePage(new PdfTemplatePageReq());

        assertNotNull(result.getData());
        assertEquals(1, result.getData().getRecords().size());
        assertEquals("T001", result.getData().getRecords().get(0).getTemplateCode());
        assertEquals("订单 PDF", result.getData().getRecords().get(0).getTemplateName());
    }

    @Test
    void pdfTemplateInfoShouldReturnRespWhenExist() {
        MdmPdfTemplate template = new MdmPdfTemplate();
        template.setId(1L);
        template.setTemplateCode("T001");
        when(mdmPdfTemplateService.selectById(1L)).thenReturn(template);

        PdfTemplateInfoReq req = new PdfTemplateInfoReq();
        req.setId(1L);

        R<PdfTemplateInfoResp> result = rest.pdfTemplateInfo(req);

        assertEquals("T001", result.getData().getTemplateCode());
    }

    @Test
    void pdfTemplateInfoShouldReturnNullWhenNotExist() {
        when(mdmPdfTemplateService.selectById(1L)).thenReturn(null);

        PdfTemplateInfoReq req = new PdfTemplateInfoReq();
        req.setId(1L);

        assertNull(rest.pdfTemplateInfo(req).getData());
    }

    @Test
    void pdfTemplateCreateShouldValidateMockDataAndCreate() {
        PdfTemplateCreateReq req = new PdfTemplateCreateReq();
        req.setTemplateCode("T001");
        req.setTemplateName("订单 PDF");
        req.setTemplateContext("<html><body>x</body></html>");
        req.setMockData("{\"name\":\"demo\"}");
        when(mdmPdfTemplateService.create(any(MdmPdfTemplate.class))).thenAnswer(inv -> inv.getArgument(0));

        R<PdfTemplateInfoResp> result = rest.pdfTemplateCreate(req);

        assertEquals("T001", result.getData().getTemplateCode());
        assertEquals("订单 PDF", result.getData().getTemplateName());
    }

    @Test
    void pdfTemplateCreateShouldRejectInvalidMockData() {
        PdfTemplateCreateReq req = new PdfTemplateCreateReq();
        req.setTemplateCode("T001");
        req.setTemplateName("订单 PDF");
        req.setTemplateContext("<html><body>x</body></html>");
        req.setMockData("not-json");

        assertThrows(ValidationException.class, () -> rest.pdfTemplateCreate(req));
        verify(mdmPdfTemplateService, never()).create(any(MdmPdfTemplate.class));
    }

    @Test
    void pdfTemplateUpdateShouldUpdate() {
        PdfTemplateUpdateReq req = new PdfTemplateUpdateReq();
        req.setId(1L);
        req.setTemplateName("新名称");
        req.setTemplateContext("<html><body>x</body></html>");
        req.setMockData("{}");
        when(mdmPdfTemplateService.update(any(MdmPdfTemplate.class))).thenAnswer(inv -> inv.getArgument(0));

        R<PdfTemplateInfoResp> result = rest.pdfTemplateUpdate(req);

        assertEquals("新名称", result.getData().getTemplateName());
    }

    @Test
    void pdfTemplateRemoveShouldDelete() {
        PdfTemplateRemoveReq req = new PdfTemplateRemoveReq();
        req.setId(2L);

        R<Void> result = rest.pdfTemplateRemove(req);

        assertNotNull(result);
        verify(mdmPdfTemplateService).deleteById(any(MdmPdfTemplate.class));
    }

    @Test
    void pdfTemplateMockShouldWritePdfToResponse() throws Exception {
        Path pdfFile = tempDir.resolve("mock.pdf");
        Files.write(pdfFile, "%PDF-1.7 mock".getBytes(StandardCharsets.UTF_8));

        PdfTemplateMockReq req = new PdfTemplateMockReq();
        req.setTemplateContext("<html><body><p>hello</p></body></html>");
        req.setMockData("{\"name\":\"demo\"}");
        when(pdfHelper.pdfRenderer(anyString())).thenReturn(pdfFile.toString());

        MockHttpServletResponse response = new MockHttpServletResponse();
        rest.pdfTemplateMock(req, response);

        assertEquals("application/pdf", response.getContentType());
        assertTrue(response.getHeader("Content-Disposition").contains("Mock_"));
    }
}
