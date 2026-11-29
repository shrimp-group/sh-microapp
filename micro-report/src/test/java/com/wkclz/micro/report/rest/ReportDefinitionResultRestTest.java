package com.wkclz.micro.report.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.report.bean.dto.ReportDefinitionResultDto;
import com.wkclz.micro.report.bean.entity.ReportDefinitionResult;
import com.wkclz.micro.report.bean.req.ReportDefinitionResultCreateReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionResultExtractReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionResultListReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionResultUpdateReq;
import com.wkclz.micro.report.bean.resp.ReportDefinitionResultResp;
import com.wkclz.micro.report.service.ReportDefinitionResultService;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表结果字段 REST 层单元测试
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportDefinitionResultRestTest {

    @Mock
    private ReportDefinitionResultService reportDefinitionResultService;

    @InjectMocks
    private ReportDefinitionResultRest rest;

    private ReportDefinitionResult result() {
        ReportDefinitionResult result = new ReportDefinitionResult();
        result.setReportCode("R001");
        result.setFieldCode("userName");
        result.setFieldName("用户名");
        return result;
    }

    @Test
    void resultListShouldConvertToResp() {
        when(reportDefinitionResultService.getResultList(any(ReportDefinitionResult.class)))
            .thenReturn(List.of(result()));

        R<List<ReportDefinitionResultResp>> resp = rest.resultList(new ReportDefinitionResultListReq());

        assertEquals(1, resp.getData().size());
        assertEquals("userName", resp.getData().get(0).getFieldCode());
    }

    @Test
    void resultCreateShouldConvertAndReturnResp() {
        when(reportDefinitionResultService.resultCreate(any(ReportDefinitionResult.class))).thenReturn(result());

        ReportDefinitionResultCreateReq req = new ReportDefinitionResultCreateReq();
        req.setReportCode("R001");
        req.setFieldCode("userName");

        R<ReportDefinitionResultResp> resp = rest.resultCreate(req);

        assertEquals("userName", resp.getData().getFieldCode());
    }

    @Test
    void resultUpdateShouldConvertAndReturnResp() {
        when(reportDefinitionResultService.resultUpdate(any(ReportDefinitionResult.class))).thenReturn(result());

        ReportDefinitionResultUpdateReq req = new ReportDefinitionResultUpdateReq();
        req.setId(1L);
        req.setReportCode("R001");
        req.setFieldCode("userName");

        R<ReportDefinitionResultResp> resp = rest.resultUpdate(req);

        assertEquals("userName", resp.getData().getFieldCode());
    }

    @Test
    void resultRemoveShouldForwardId() {
        when(reportDefinitionResultService.resultRemove(any(ReportDefinitionResult.class))).thenReturn(1);

        RemoveReq req = new RemoveReq();
        req.setId(1L);

        R<Integer> resp = rest.resultRemove(req);

        assertEquals(1, resp.getData());
        verify(reportDefinitionResultService).resultRemove(any(ReportDefinitionResult.class));
    }

    @Test
    void resultExtractShouldConvertToResp() {
        when(reportDefinitionResultService.resultsExtract(any(ReportDefinitionResultDto.class)))
            .thenReturn(List.of(result()));

        ReportDefinitionResultExtractReq req = new ReportDefinitionResultExtractReq();
        req.setReportCode("R001");
        req.setReportScript("SELECT user_name FROM t");

        R<List<ReportDefinitionResultResp>> resp = rest.resultExtract(req);

        assertEquals(1, resp.getData().size());
    }

}
