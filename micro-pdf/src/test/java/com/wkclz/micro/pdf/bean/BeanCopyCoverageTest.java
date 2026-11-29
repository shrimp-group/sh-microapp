package com.wkclz.micro.pdf.bean;

import com.wkclz.micro.pdf.bean.entity.MdmPdfTemplate;
import com.wkclz.micro.pdf.bean.req.PdfTemplateCreateReq;
import com.wkclz.micro.pdf.bean.req.PdfTemplateInfoReq;
import com.wkclz.micro.pdf.bean.req.PdfTemplateMockReq;
import com.wkclz.micro.pdf.bean.req.PdfTemplatePageReq;
import com.wkclz.micro.pdf.bean.req.PdfTemplateRemoveReq;
import com.wkclz.micro.pdf.bean.req.PdfTemplateUpdateReq;
import com.wkclz.micro.pdf.bean.resp.PdfTemplateInfoResp;
import com.wkclz.micro.pdf.bean.resp.PdfTemplatePageResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * bean 包全量覆盖测试：
 * Req/Resp 通过 CopyCoverageTestSupport.coverAll 安全遍历（无手写拷贝方法时为空遍历）；
 * MdmPdfTemplate 的手写 copy/copyIfNotNull 由工具逐字段断言，null 分支在此专项补充。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/req/resp）
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                MdmPdfTemplate.class,
                // req
                PdfTemplateCreateReq.class,
                PdfTemplateInfoReq.class,
                PdfTemplateMockReq.class,
                PdfTemplatePageReq.class,
                PdfTemplateRemoveReq.class,
                PdfTemplateUpdateReq.class,
                // resp
                PdfTemplateInfoResp.class,
                PdfTemplatePageResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        CopyCoverageTestSupport.coverAll(allBeanClasses());
    }

    @Test
    void templateCopyShouldCoverNullBranches() {
        // source 为 null：target 为 null 时方法内自动创建并直接返回
        assertNotNull(MdmPdfTemplate.copy(null, null));
        assertNotNull(MdmPdfTemplate.copyIfNotNull(null, null));

        // target 为 null、source 有值：返回新建对象并完成全量拷贝
        MdmPdfTemplate source = filledTemplate();
        MdmPdfTemplate copied = MdmPdfTemplate.copy(source, null);
        assertEquals(source.getTemplateCode(), copied.getTemplateCode());
        assertEquals(source.getTemplateName(), copied.getTemplateName());
        assertEquals(source.getTemplateContext(), copied.getTemplateContext());
        assertEquals(source.getMockData(), copied.getMockData());
    }

    /**
     * 全字段测试数据
     */
    private MdmPdfTemplate filledTemplate() {
        MdmPdfTemplate template = new MdmPdfTemplate();
        template.setId(1L);
        template.setTemplateCode("T001");
        template.setTemplateName("订单 PDF");
        template.setTemplateContext("<html><body><p>demo</p></body></html>");
        template.setMockData("{\"name\":\"demo\"}");
        template.setSort(1);
        template.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        template.setCreateBy("admin");
        template.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        template.setUpdateBy("ops");
        template.setRemark("remark");
        template.setVersion(3);
        return template;
    }
}
