package com.wkclz.micro.shorturl.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.micro.shorturl.bean.dto.SuStatSummaryDto;
import com.wkclz.micro.shorturl.bean.entity.SuVisitLog;
import com.wkclz.micro.shorturl.bean.req.SuStatSummaryReq;
import com.wkclz.micro.shorturl.mapper.SuVisitLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 访问明细服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * BaseService 泛型 mapper 字段无法由 @InjectMocks 注入，通过 ReflectionTestUtils 手动注入
 */
@ExtendWith(MockitoExtension.class)
class SuVisitLogServiceTest {

    @Mock
    private SuVisitLogMapper mapper;

    private SuVisitLogService service;

    @BeforeEach
    void setUp() {
        service = new SuVisitLogService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getLogPageShouldReturnPageData() {
        Page<SuVisitLog> page = new Page<>(1, 10);
        page.setTotal(1);
        SuVisitLog logRow = new SuVisitLog();
        logRow.setShortCode("abc234");
        page.add(logRow);
        when(mapper.getLogList(any(SuVisitLog.class))).thenReturn(page);

        PageData<SuVisitLog> result = service.getLogPage(new SuVisitLog());

        assertEquals(1, result.getRecords().size());
        assertEquals("abc234", result.getRecords().get(0).getShortCode());
    }

    @Test
    void statByCodeShouldDelegateToMapper() {
        SuStatSummaryReq req = new SuStatSummaryReq();
        req.setShortCode("abc234");
        SuStatSummaryDto dto = new SuStatSummaryDto();
        dto.setShortCode("abc234");
        dto.setPv(10L);
        dto.setUv(3L);
        when(mapper.statByCode(req)).thenReturn(List.of(dto));

        List<SuStatSummaryDto> result = service.statByCode(req);

        assertEquals(1, result.size());
        assertEquals(10L, result.get(0).getPv());
        assertEquals(3L, result.get(0).getUv());
    }

    @Test
    void statByBizTypeShouldDelegateToMapper() {
        SuStatSummaryReq req = new SuStatSummaryReq();
        req.setBizType("mall");
        SuStatSummaryDto dto = new SuStatSummaryDto();
        dto.setBizType("mall");
        dto.setPv(7L);
        dto.setUv(2L);
        when(mapper.statByBizType(req)).thenReturn(List.of(dto));

        List<SuStatSummaryDto> result = service.statByBizType(req);

        assertEquals(1, result.size());
        assertEquals("mall", result.get(0).getBizType());
        assertEquals(7L, result.get(0).getPv());
    }

}
