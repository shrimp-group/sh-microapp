package com.wkclz.micro.pdf.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.pdf.bean.entity.MdmPdfTemplate;
import com.wkclz.micro.pdf.mapper.MdmPdfTemplateMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * PDF 模板服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * BaseService 泛型 mapper 字段无法由 @InjectMocks 注入，通过 ReflectionTestUtils 手动注入
 */
@ExtendWith(MockitoExtension.class)
class MdmPdfTemplateServiceTest {

    @Mock
    private MdmPdfTemplateMapper mapper;

    private MdmPdfTemplateService service;

    @BeforeEach
    void setUp() {
        service = new MdmPdfTemplateService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getPdfTemplatePageShouldReturnPageData() {
        Page<MdmPdfTemplate> page = new Page<>(1, 10);
        page.setTotal(1);
        MdmPdfTemplate template = new MdmPdfTemplate();
        template.setTemplateCode("T001");
        page.add(template);
        when(mapper.getPdfTemplateList(any(MdmPdfTemplate.class))).thenReturn(page);

        PageData<MdmPdfTemplate> result = service.getPdfTemplatePage(new MdmPdfTemplate());

        assertEquals(1, result.getRecords().size());
        assertEquals("T001", result.getRecords().get(0).getTemplateCode());
    }

    @Test
    void createShouldInsertWhenCodeBlank() {
        // 模板编码为空：跳过查重直接入库
        MdmPdfTemplate entity = new MdmPdfTemplate();
        entity.setTemplateName("订单 PDF");
        when(mapper.insert(any(MdmPdfTemplate.class))).thenReturn(1);

        MdmPdfTemplate result = service.create(entity);

        assertNotNull(result);
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldInsertWhenCodeNotDuplicate() {
        MdmPdfTemplate entity = new MdmPdfTemplate();
        entity.setTemplateCode("T001");
        when(mapper.selectOneByEntity(any(MdmPdfTemplate.class))).thenReturn(null);
        when(mapper.insert(any(MdmPdfTemplate.class))).thenReturn(1);

        MdmPdfTemplate result = service.create(entity);

        assertNotNull(result);
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldPassWhenDuplicateSameId() {
        // 查到的重复记录 id 与入参一致：自身更新场景，放行
        MdmPdfTemplate entity = new MdmPdfTemplate();
        entity.setId(1L);
        entity.setTemplateCode("T001");
        MdmPdfTemplate existing = new MdmPdfTemplate();
        existing.setId(1L);
        when(mapper.selectOneByEntity(any(MdmPdfTemplate.class))).thenReturn(existing);
        when(mapper.insert(any(MdmPdfTemplate.class))).thenReturn(1);

        MdmPdfTemplate result = service.create(entity);

        assertEquals("T001", result.getTemplateCode());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldRejectDuplicateCode() {
        MdmPdfTemplate entity = new MdmPdfTemplate();
        entity.setId(2L);
        entity.setTemplateCode("T001");
        MdmPdfTemplate existing = new MdmPdfTemplate();
        existing.setId(1L);
        when(mapper.selectOneByEntity(any(MdmPdfTemplate.class))).thenReturn(existing);

        assertThrows(ValidationException.class, () -> service.create(entity));
        verify(mapper, never()).insert(any(MdmPdfTemplate.class));
    }

    @Test
    void updateShouldMergeIntoOldEntity() {
        MdmPdfTemplate entity = new MdmPdfTemplate();
        entity.setId(1L);
        entity.setTemplateName("新名称");
        MdmPdfTemplate old = new MdmPdfTemplate();
        old.setId(1L);
        old.setTemplateCode("T001");
        old.setTemplateName("旧名称");
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(MdmPdfTemplate.class))).thenReturn(1);

        MdmPdfTemplate result = service.update(entity);

        assertNotNull(result);
        assertEquals("新名称", result.getTemplateName());
        assertEquals("T001", result.getTemplateCode());
        verify(mapper).updateByIdSelective(old);
    }

    @Test
    void updateShouldRejectWhenRecordNotExist() {
        MdmPdfTemplate entity = new MdmPdfTemplate();
        entity.setId(1L);
        when(mapper.selectById(1L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
        verify(mapper, never()).updateByIdSelective(any(MdmPdfTemplate.class));
    }
}
