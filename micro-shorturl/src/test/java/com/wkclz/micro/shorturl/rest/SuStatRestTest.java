package com.wkclz.micro.shorturl.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.shorturl.bean.dto.SuStatSummaryDto;
import com.wkclz.micro.shorturl.bean.entity.SuVisitLog;
import com.wkclz.micro.shorturl.bean.req.SuStatSummaryReq;
import com.wkclz.micro.shorturl.bean.req.SuVisitLogPageReq;
import com.wkclz.micro.shorturl.bean.resp.SuStatSummaryResp;
import com.wkclz.micro.shorturl.bean.resp.SuVisitLogPageResp;
import com.wkclz.micro.shorturl.service.SuVisitLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 短链统计 REST 层单元测试：mock Service，验证 groupBy 分发、非法值报错与明细分页转发
 */
@ExtendWith(MockitoExtension.class)
class SuStatRestTest {

    @Mock
    private SuVisitLogService suVisitLogService;

    @InjectMocks
    private SuStatRest rest;

    private SuStatSummaryDto dto() {
        SuStatSummaryDto dto = new SuStatSummaryDto();
        dto.setShortCode("abc234");
        dto.setBizType("promo");
        dto.setPv(10L);
        dto.setUv(3L);
        return dto;
    }

    @Test
    void statSummaryShouldReturnByCode() {
        SuStatSummaryReq req = new SuStatSummaryReq();
        req.setGroupBy("code");
        when(suVisitLogService.statByCode(req)).thenReturn(List.of(dto()));

        R<List<SuStatSummaryResp>> result = rest.statSummary(req);

        assertEquals(1, result.getData().size());
        assertEquals("abc234", result.getData().get(0).getShortCode());
        assertEquals(10L, result.getData().get(0).getPv());
        assertEquals(3L, result.getData().get(0).getUv());
        verify(suVisitLogService, never()).statByBizType(any(SuStatSummaryReq.class));
    }

    @Test
    void statSummaryShouldReturnByBizType() {
        SuStatSummaryReq req = new SuStatSummaryReq();
        req.setGroupBy("bizType");
        when(suVisitLogService.statByBizType(req)).thenReturn(List.of(dto()));

        R<List<SuStatSummaryResp>> result = rest.statSummary(req);

        assertEquals(1, result.getData().size());
        assertEquals("promo", result.getData().get(0).getBizType());
        verify(suVisitLogService, never()).statByCode(any(SuStatSummaryReq.class));
    }

    @Test
    void statSummaryShouldThrowWhenGroupByIllegal() {
        SuStatSummaryReq req = new SuStatSummaryReq();
        req.setGroupBy("day");

        assertThrows(ValidationException.class, () -> rest.statSummary(req));
        verify(suVisitLogService, never()).statByCode(any(SuStatSummaryReq.class));
        verify(suVisitLogService, never()).statByBizType(any(SuStatSummaryReq.class));
    }

    @Test
    void statSummaryShouldThrowWhenGroupByNull() {
        SuStatSummaryReq req = new SuStatSummaryReq();

        assertThrows(ValidationException.class, () -> rest.statSummary(req));
        verify(suVisitLogService, never()).statByCode(any(SuStatSummaryReq.class));
        verify(suVisitLogService, never()).statByBizType(any(SuStatSummaryReq.class));
    }

    @Test
    void statPageShouldConvertRecords() {
        SuVisitLog visitLog = new SuVisitLog();
        visitLog.setShortCode("abc234");
        visitLog.setBizType("promo");
        PageData<SuVisitLog> page = PageData.of(List.of(visitLog), 1L, 10L);
        when(suVisitLogService.getLogPage(any(SuVisitLog.class))).thenReturn(page);

        R<PageData<SuVisitLogPageResp>> result = rest.statPage(new SuVisitLogPageReq());

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("abc234", result.getData().getRecords().get(0).getShortCode());
        assertEquals("promo", result.getData().getRecords().get(0).getBizType());
    }

}
