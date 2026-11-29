package com.wkclz.micro.report.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.report.bean.dto.ReportDefinitionParamDto;
import com.wkclz.micro.report.bean.entity.ReportDefinitionParam;
import com.wkclz.micro.report.bean.req.ReportDefinitionParamCreateReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionParamExtractReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionParamListReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionParamUpdateReq;
import com.wkclz.micro.report.bean.resp.ReportDefinitionParamResp;
import com.wkclz.micro.report.service.ReportDefinitionParamService;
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
 * 报表参数 REST 层单元测试
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportDefinitionParamRestTest {

    @Mock
    private ReportDefinitionParamService reportDefinitionParamService;

    @InjectMocks
    private ReportDefinitionParamRest rest;

    private ReportDefinitionParam param() {
        ReportDefinitionParam param = new ReportDefinitionParam();
        param.setReportCode("R001");
        param.setFieldCode("name");
        param.setFieldName("名称");
        return param;
    }

    @Test
    void paramListShouldConvertToResp() {
        when(reportDefinitionParamService.getParamList(any(ReportDefinitionParam.class)))
            .thenReturn(List.of(param()));

        R<List<ReportDefinitionParamResp>> result = rest.paramList(new ReportDefinitionParamListReq());

        assertEquals(1, result.getData().size());
        assertEquals("name", result.getData().get(0).getFieldCode());
    }

    @Test
    void paramCreateShouldConvertAndReturnResp() {
        when(reportDefinitionParamService.paramCreate(any(ReportDefinitionParam.class))).thenReturn(param());

        ReportDefinitionParamCreateReq req = new ReportDefinitionParamCreateReq();
        req.setReportCode("R001");
        req.setFieldCode("name");

        R<ReportDefinitionParamResp> result = rest.paramCreate(req);

        assertEquals("name", result.getData().getFieldCode());
    }

    @Test
    void paramUpdateShouldConvertAndReturnResp() {
        when(reportDefinitionParamService.paramUpdate(any(ReportDefinitionParam.class))).thenReturn(param());

        ReportDefinitionParamUpdateReq req = new ReportDefinitionParamUpdateReq();
        req.setId(1L);
        req.setReportCode("R001");
        req.setFieldCode("name");

        R<ReportDefinitionParamResp> result = rest.paramUpdate(req);

        assertEquals("name", result.getData().getFieldCode());
    }

    @Test
    void paramRemoveShouldForwardId() {
        when(reportDefinitionParamService.paramRemove(any(ReportDefinitionParam.class))).thenReturn(1);

        RemoveReq req = new RemoveReq();
        req.setId(1L);

        R<Integer> result = rest.paramRemove(req);

        assertEquals(1, result.getData());
        verify(reportDefinitionParamService).paramRemove(any());
    }

    @Test
    void paramExtractShouldConvertToResp() {
        when(reportDefinitionParamService.paramsExtract(any(ReportDefinitionParamDto.class)))
            .thenReturn(List.of(param()));

        ReportDefinitionParamExtractReq req = new ReportDefinitionParamExtractReq();
        req.setReportCode("R001");
        req.setReportScript("SELECT 1 FROM t WHERE a = #{name}");

        R<List<ReportDefinitionParamResp>> result = rest.paramExtract(req);

        assertEquals(1, result.getData().size());
    }

}
