package com.wkclz.micro.report.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.report.bean.dto.ReportDefinitionDto;
import com.wkclz.micro.report.bean.entity.ReportDefinition;
import com.wkclz.micro.report.bean.req.ReportDefinitionCreateReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionInfoReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionPageReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionTestReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionUpdateReq;
import com.wkclz.micro.report.bean.resp.ReportDefinitionPageResp;
import com.wkclz.micro.report.bean.resp.ReportDefinitionResp;
import com.wkclz.micro.report.service.ReportDefinitionService;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表定义 REST 层单元测试：验证参数转发与 Resp 组装
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportDefinitionRestTest {

    @Mock
    private ReportDefinitionService reportDefinitionService;

    @InjectMocks
    private ReportDefinitionRest rest;

    private ReportDefinition definition() {
        ReportDefinition def = new ReportDefinition();
        def.setId(1L);
        def.setReportCode("R001");
        def.setReportName("报表1");
        return def;
    }

    @Test
    void definitionPageShouldConvertToResp() {
        PageData<ReportDefinitionDto> page = PageData.of(List.of(new ReportDefinitionDto()), 1L, 1L, 10L);
        when(reportDefinitionService.getDefinitionPage(any())).thenReturn(page);

        R<PageData<ReportDefinitionPageResp>> result = rest.definitionPage(new ReportDefinitionPageReq());

        assertEquals(1, result.getData().getRecords().size());
    }

    @Test
    void definitionDetailShouldReturnErrorWhenMissing() {
        when(reportDefinitionService.getDefinitionDetail(1L)).thenReturn(null);

        ReportDefinitionInfoReq req = new ReportDefinitionInfoReq();
        req.setId(1L);
        R<ReportDefinitionResp> result = rest.definitionDetail(req);

        assertNull(result.getData());
    }

    @Test
    void definitionDetailShouldReturnRespWhenFound() {
        when(reportDefinitionService.getDefinitionDetail(1L)).thenReturn(definition());

        ReportDefinitionInfoReq req = new ReportDefinitionInfoReq();
        req.setId(1L);
        R<ReportDefinitionResp> result = rest.definitionDetail(req);

        assertEquals("R001", result.getData().getReportCode());
    }

    @Test
    void definitionCreateShouldConvertAndReturnResp() {
        when(reportDefinitionService.definitionCreate(any())).thenReturn(definition());

        ReportDefinitionCreateReq req = new ReportDefinitionCreateReq();
        req.setReportCode("R001");
        req.setReportName("报表1");

        R<ReportDefinitionResp> result = rest.definitionCreate(req);

        assertEquals("R001", result.getData().getReportCode());
    }

    @Test
    void definitionUpdateShouldConvertAndReturnResp() {
        when(reportDefinitionService.definitionUpdate(any())).thenReturn(definition());

        ReportDefinitionUpdateReq req = new ReportDefinitionUpdateReq();
        req.setId(1L);
        req.setReportCode("R001");

        R<ReportDefinitionResp> result = rest.definitionUpdate(req);

        assertEquals("R001", result.getData().getReportCode());
    }

    @Test
    void definitionRemoveShouldForwardId() {
        when(reportDefinitionService.definitionRemove(any())).thenReturn(1);

        RemoveReq req = new RemoveReq();
        req.setId(1L);
        R<Integer> result = rest.definitionRemove(req);

        assertEquals(1, result.getData());
        verify(reportDefinitionService).definitionRemove(any());
    }

    @Test
    void definitionTestShouldDefaultCurrentAndSize() {
        // current/size 为 null 时默认 1/10
        ReportDefinitionTestReq req = new ReportDefinitionTestReq();
        req.setReportCode("R001");
        req.setResultType("LIST");
        req.setReportScript("SELECT 1");
        req.setParams(Map.of("name", "tom"));
        when(reportDefinitionService.definitionTest("R001", "LIST", "SELECT 1", null, null, null, 1, 10,
            req.getParams())).thenReturn("ok");

        R<Object> result = rest.definitionTest(req);

        assertEquals("ok", result.getData());
    }

    @Test
    void definitionTestShouldForwardExplicitPaging() {
        ReportDefinitionTestReq req = new ReportDefinitionTestReq();
        req.setReportCode("R001");
        req.setResultType("PAGE");
        req.setReportScript("SELECT 1");
        req.setCurrent(2);
        req.setSize(5);
        when(reportDefinitionService.definitionTest("R001", "PAGE", "SELECT 1", null, null, null, 2, 5,
            null)).thenReturn("ok");

        R<Object> result = rest.definitionTest(req);

        assertEquals("ok", result.getData());
    }

}
