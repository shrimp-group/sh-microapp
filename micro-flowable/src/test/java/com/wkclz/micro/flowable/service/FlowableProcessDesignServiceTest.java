package com.wkclz.micro.flowable.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.flowable.bean.entity.FlowableProcessDesign;
import com.wkclz.micro.flowable.bean.req.DesignPageReq;
import com.wkclz.micro.flowable.bean.resp.DesignPageResp;
import com.wkclz.micro.flowable.mapper.FlowableProcessDesignMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程设计服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖：BPMN 分类归一化（targetNamespace 改写/补插/幂等）、process id/name 归一化、
 * 分页查询（PageHelper Page 包装）、按设计编码查询
 */
@ExtendWith(MockitoExtension.class)
class FlowableProcessDesignServiceTest {

    @Mock
    private FlowableProcessDesignMapper mapper;

    private FlowableProcessDesignService service;

    @BeforeEach
    void setUp() {
        // BaseService 泛型 mapper 字段 @InjectMocks 注入不了，手动反射注入
        service = new FlowableProcessDesignService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    /** bpmn-js 默认导出格式（默认命名空间，多行） */
    private static final String XML_DEFAULT_NS = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL" xmlns:flowable="http://flowable.org/bpmn" targetNamespace="http://bpmn.io/schema/bpmn">
              <process id="flow_123" name="请假流程" isExecutable="true">
                <startEvent id="start_1" />
              </process>
            </definitions>
            """;

    /** 带命名空间前缀且无 targetNamespace 属性的格式 */
    private static final String XML_NO_TARGET_NS = """
            <?xml version="1.0" encoding="UTF-8"?>
            <bpmn2:definitions xmlns:bpmn2="http://www.omg.org/spec/BPMN/20100524/MODEL" id="defs_1">
              <bpmn2:process id="flow_123" name="请假流程" isExecutable="true" />
            </bpmn2:definitions>
            """;

    @Test
    void shouldRewriteTargetNamespaceToCategory() {
        String result = service.normalizeCategory(XML_DEFAULT_NS, "CAT_LEAVE");
        // targetNamespace 改写为分类编码，process 与其余内容不变
        assertTrue(result.contains("targetNamespace=\"CAT_LEAVE\""));
        assertFalse(result.contains("http://bpmn.io/schema/bpmn"));
        assertTrue(result.contains("<process id=\"flow_123\" name=\"请假流程\" isExecutable=\"true\">"));
        assertTrue(result.contains("xmlns:flowable=\"http://flowable.org/bpmn\""));
    }

    @Test
    void shouldInsertTargetNamespaceWhenMissing() {
        String result = service.normalizeCategory(XML_NO_TARGET_NS, "CAT_LEAVE");
        // 无 targetNamespace 属性时补插在 definitions 标签名后
        assertTrue(result.contains("<bpmn2:definitions targetNamespace=\"CAT_LEAVE\" xmlns:bpmn2=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" id=\"defs_1\">"));
    }

    @Test
    void shouldEscapeQuoteInCategory() {
        String result = service.normalizeCategory(XML_DEFAULT_NS, "CAT\"X");
        // 分类编码含引号时转义
        assertTrue(result.contains("targetNamespace=\"CAT&quot;X\""));
    }

    @Test
    void shouldBeIdempotent() {
        String once = service.normalizeCategory(XML_DEFAULT_NS, "CAT_LEAVE");
        String twice = service.normalizeCategory(once, "CAT_LEAVE");
        assertEquals(once, twice);
    }

    @Test
    void shouldReturnOriginalWhenCategoryBlank() {
        assertEquals(XML_DEFAULT_NS, service.normalizeCategory(XML_DEFAULT_NS, null));
        assertEquals(XML_DEFAULT_NS, service.normalizeCategory(XML_DEFAULT_NS, ""));
    }

    @Test
    void shouldThrowWhenDefinitionsMissing() {
        assertThrows(ValidationException.class, () -> service.normalizeCategory("<process id=\"p1\" />", "CAT_LEAVE"));
    }

    @Test
    void shouldRewriteProcessIdAndName() {
        String result = service.normalizeProcess(XML_DEFAULT_NS, "flow_001", "新名称");
        assertTrue(result.contains("<process id=\"flow_001\" name=\"新名称\" isExecutable=\"true\">"));
        assertFalse(result.contains("flow_123"));
    }

    @Test
    void shouldInsertNameAttributeWhenMissing() {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL" targetNamespace="ns">
                  <process id="flow_123" isExecutable="true" />
                </definitions>
                """;
        String result = service.normalizeProcess(xml, "flow_001", "新名称");
        // process 节点无 name 属性时补插在 id 之后
        assertTrue(result.contains("<process id=\"flow_001\" name=\"新名称\" isExecutable=\"true\" />"));
    }

    @Test
    void shouldUseEmptyNameWhenDesignNameNull() {
        String xml = "<definitions><process id=\"p1\" /></definitions>";
        String result = service.normalizeProcess(xml, "flow_001", null);
        assertTrue(result.contains("id=\"flow_001\" name=\"\""));
    }

    @Test
    void shouldEscapeQuoteInDesignName() {
        String result = service.normalizeProcess(XML_DEFAULT_NS, "flow_001", "名\"称");
        assertTrue(result.contains("name=\"名&quot;称\""));
    }

    @Test
    void shouldSupportNamespacedProcessTag() {
        String result = service.normalizeProcess(XML_NO_TARGET_NS, "flow_001", "新名称");
        assertTrue(result.contains("<bpmn2:process id=\"flow_001\" name=\"新名称\" isExecutable=\"true\" />"));
    }

    @Test
    void shouldBeIdempotentForProcessNormalize() {
        String once = service.normalizeProcess(XML_DEFAULT_NS, "flow_001", "新名称");
        String twice = service.normalizeProcess(once, "flow_001", "新名称");
        assertEquals(once, twice);
    }

    @Test
    void shouldThrowWhenXmlBlank() {
        assertThrows(ValidationException.class, () -> service.normalizeProcess(null, "flow_001", "name"));
        assertThrows(ValidationException.class, () -> service.normalizeProcess("", "flow_001", "name"));
    }

    @Test
    void shouldThrowWhenProcessTagMissing() {
        assertThrows(ValidationException.class, () -> service.normalizeProcess("<definitions />", "flow_001", "name"));
    }

    @Test
    void shouldThrowWhenProcessIdMissing() {
        assertThrows(ValidationException.class, () -> service.normalizeProcess("<definitions><process /></definitions>", "flow_001", "name"));
    }

    @Test
    void getDesignPageShouldWrapPageHelperPage() {
        DesignPageResp row = new DesignPageResp();
        Page<DesignPageResp> page = new Page<>();
        page.add(row);
        page.setTotal(1);
        doReturn(page).when(mapper).getDesignPage(any(DesignPageReq.class));

        PageData<DesignPageResp> data = service.getDesignPage(new DesignPageReq());

        assertEquals(1, data.getRecords().size());
        assertSame(row, data.getRecords().get(0));
        verify(mapper).getDesignPage(any(DesignPageReq.class));
    }

    @Test
    void selectByDesignCodeShouldShortCircuitOnBlank() {
        assertNull(service.selectByDesignCode(null));
        assertNull(service.selectByDesignCode(""));
    }

    @Test
    void selectByDesignCodeShouldDelegate() {
        FlowableProcessDesign design = new FlowableProcessDesign();
        design.setDesignCode("flow_001");
        when(mapper.selectOneByEntity(any(FlowableProcessDesign.class))).thenReturn(design);

        FlowableProcessDesign result = service.selectByDesignCode("flow_001");

        assertSame(design, result);
    }
}
