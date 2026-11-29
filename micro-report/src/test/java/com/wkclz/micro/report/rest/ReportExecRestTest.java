package com.wkclz.micro.report.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.report.bean.dto.ReportDefinitionDto;
import com.wkclz.micro.report.bean.entity.ReportDefinitionParam;
import com.wkclz.micro.report.bean.entity.ReportDefinitionResult;
import com.wkclz.micro.report.bean.req.ReportExecInfoReq;
import com.wkclz.micro.report.bean.req.ReportExecQueryReq;
import com.wkclz.micro.report.bean.resp.ReportExecInfoResp;
import com.wkclz.micro.report.bean.resp.ReportExecOptionsResp;
import com.wkclz.micro.report.helper.ReportExportHelper;
import com.wkclz.micro.report.service.ReportExecService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表执行 REST 层单元测试
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportExecRestTest {

    @Mock
    private ReportExecService reportExecService;
    @Mock
    private ReportExportHelper reportExportHelper;

    @InjectMocks
    private ReportExecRest rest;

    private ReportDefinitionDto dto() {
        ReportDefinitionDto dto = new ReportDefinitionDto();
        dto.setReportCode("R001");
        dto.setReportName("报表1");
        return dto;
    }

    @Test
    void execOptionsShouldConvertToResp() {
        when(reportExecService.getReportOptions()).thenReturn(List.of(dto()));

        R<List<ReportExecOptionsResp>> result = rest.execOptions();

        assertEquals(1, result.getData().size());
        assertEquals("R001", result.getData().get(0).getReportCode());
    }

    @Test
    void execInfoShouldAttachParamsAndResults() {
        ReportDefinitionDto info = dto();
        info.setParams(List.of(new ReportDefinitionParam()));
        info.setResults(List.of(new ReportDefinitionResult()));
        when(reportExecService.getReportInfo("R001")).thenReturn(info);

        ReportExecInfoReq req = new ReportExecInfoReq();
        req.setReportCode("R001");
        R<ReportExecInfoResp> result = rest.execInfo(req);

        assertEquals("R001", result.getData().getReportCode());
        assertEquals(1, result.getData().getParams().size());
        assertEquals(1, result.getData().getResults().size());
    }

    @Test
    void execInfoShouldHandleNullParamsAndResults() {
        when(reportExecService.getReportInfo("R001")).thenReturn(dto());

        ReportExecInfoReq req = new ReportExecInfoReq();
        req.setReportCode("R001");
        R<ReportExecInfoResp> result = rest.execInfo(req);

        assertEquals("R001", result.getData().getReportCode());
    }

    @Test
    void execQueryShouldCollectDynamicParamsFromRequest() {
        ReportExecQueryReq req = new ReportExecQueryReq();
        req.setReportCode("R001");
        req.setCurrent(1);
        req.setSize(10);

        Map<String, String[]> parameterMap = new HashMap<>();
        parameterMap.put("name", new String[]{"tom"});
        parameterMap.put("tags", new String[]{"a", "b"});
        parameterMap.put("params[city]", new String[]{"hz"});
        HttpServletRequest request = org.mockito.Mockito.mock(HttpServletRequest.class);
        when(request.getParameterMap()).thenReturn(parameterMap);
        when(reportExecService.execQuery(eq("R001"), any(), eq(1), eq(10))).thenReturn("ok");

        R<Object> result = rest.execQuery(req, request);

        // 动态参数收集：多值取数组、params[ 前缀过滤、分页字段移除
        verify(reportExecService).execQuery(eq("R001"), org.mockito.ArgumentMatchers.argThat(params ->
            "tom".equals(params.get("name"))
                && params.get("tags") instanceof String[]
                && !params.containsKey("params[city]")
                && !params.containsKey("reportCode")
                && !params.containsKey("current")
                && !params.containsKey("size")), eq(1), eq(10));
        assertEquals("ok", result.getData());
    }

    @Test
    void execQueryShouldOverlayParamsFromRequest() {
        ReportExecQueryReq req = new ReportExecQueryReq();
        req.setReportCode("R001");
        Map<String, Object> predefined = new HashMap<>();
        predefined.put("bizNo", "N1");
        req.setParams(predefined);

        HttpServletRequest request = org.mockito.Mockito.mock(HttpServletRequest.class);
        when(request.getParameterMap()).thenReturn(Map.of("bizNo", new String[]{"overridden"}));
        when(reportExecService.execQuery(eq("R001"), any(), isNull(), isNull())).thenReturn("ok");

        R<Object> result = rest.execQuery(req, request);

        // request 中同名 query 参数按原有行为覆盖 req.params
        verify(reportExecService).execQuery(eq("R001"), org.mockito.ArgumentMatchers.argThat(params ->
            "overridden".equals(params.get("bizNo"))), isNull(), isNull());
        assertEquals("ok", result.getData());
    }

    @Test
    void execExportShouldDelegateToExportHelper() {
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("reportCode", "R001");
        requestBody.put("name", "tom");

        List<LinkedHashMap<String, Object>> data = List.of(new LinkedHashMap<>());
        LinkedHashMap<String, String> headers = new LinkedHashMap<>();
        headers.put("userName", "用户名");
        when(reportExecService.getReportData("R001", requestBody)).thenReturn(data);
        when(reportExecService.getExportHeaders("R001")).thenReturn(headers);

        HttpServletResponse response = new MockHttpServletResponse();
        rest.execExport(requestBody, response);

        verify(reportExportHelper).export(response, data, headers, "R001");
    }

    @Test
    void execExportShouldUseDefaultFileNameWhenCodeMissing() {
        Map<String, Object> requestBody = new HashMap<>();
        List<LinkedHashMap<String, Object>> data = List.of();
        when(reportExecService.getReportData(isNull(), eq(requestBody))).thenReturn(data);
        when(reportExecService.getExportHeaders(isNull())).thenReturn(new LinkedHashMap<>());

        HttpServletResponse response = new MockHttpServletResponse();
        rest.execExport(requestBody, response);

        verify(reportExportHelper).export(response, data, new LinkedHashMap<>(), "report");
        assertTrue(true);
    }

}
