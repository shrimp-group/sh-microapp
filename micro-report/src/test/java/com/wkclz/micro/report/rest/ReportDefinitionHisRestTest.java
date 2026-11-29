package com.wkclz.micro.report.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.report.bean.entity.ReportDefinitionHis;
import com.wkclz.micro.report.bean.req.ReportDefinitionHisInfoReq;
import com.wkclz.micro.report.bean.req.ReportDefinitionHisPageReq;
import com.wkclz.micro.report.bean.resp.ReportDefinitionHisPageResp;
import com.wkclz.micro.report.bean.resp.ReportDefinitionHisResp;
import com.wkclz.micro.report.service.ReportDefinitionHisService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 报表定义历史 REST 层单元测试
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportDefinitionHisRestTest {

    @Mock
    private ReportDefinitionHisService reportDefinitionHisService;

    @InjectMocks
    private ReportDefinitionHisRest rest;

    @Test
    void hisPageShouldConvertToResp() {
        PageData<ReportDefinitionHis> page = PageData.of(List.of(new ReportDefinitionHis()), 1L, 1L, 10L);
        when(reportDefinitionHisService.getHisPage(any())).thenReturn(page);

        R<PageData<ReportDefinitionHisPageResp>> result = rest.hisPage(new ReportDefinitionHisPageReq());

        assertEquals(1, result.getData().getRecords().size());
    }

    @Test
    void hisDetailShouldReturnErrorWhenMissing() {
        when(reportDefinitionHisService.getHisDetail(1L)).thenReturn(null);

        ReportDefinitionHisInfoReq req = new ReportDefinitionHisInfoReq();
        req.setId(1L);

        R<ReportDefinitionHisResp> result = rest.hisDetail(req);

        assertNull(result.getData());
    }

    @Test
    void hisDetailShouldReturnRespWhenFound() {
        ReportDefinitionHis his = new ReportDefinitionHis();
        his.setReportCode("R001");
        when(reportDefinitionHisService.getHisDetail(1L)).thenReturn(his);

        ReportDefinitionHisInfoReq req = new ReportDefinitionHisInfoReq();
        req.setId(1L);

        R<ReportDefinitionHisResp> result = rest.hisDetail(req);

        assertEquals("R001", result.getData().getReportCode());
    }

}
