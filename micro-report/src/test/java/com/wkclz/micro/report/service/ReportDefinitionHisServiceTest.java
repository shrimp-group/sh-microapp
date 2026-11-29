package com.wkclz.micro.report.service;

import com.wkclz.core.base.PageData;
import com.wkclz.micro.report.bean.entity.ReportDefinitionHis;
import com.wkclz.micro.report.mapper.ReportDefinitionHisMapper;
import com.github.pagehelper.Page;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 报表定义历史服务单元测试
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportDefinitionHisServiceTest {

    @Mock
    private ReportDefinitionHisMapper mapper;

    private ReportDefinitionHisService service;

    @BeforeEach
    void setUp() {
        service = new ReportDefinitionHisService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getHisPageShouldReturnPageData() {
        Page<ReportDefinitionHis> page = new Page<>(1, 10);
        page.setTotal(1);
        page.add(new ReportDefinitionHis());
        when(mapper.getHisList(any())).thenReturn(page);

        PageData<ReportDefinitionHis> result = service.getHisPage(new ReportDefinitionHis());

        assertEquals(1, result.getRecords().size());
        assertEquals(1L, result.getTotal());
    }

    @Test
    void getHisDetailShouldDelegateToMapper() {
        ReportDefinitionHis his = new ReportDefinitionHis();
        when(mapper.selectById(2L)).thenReturn(his);

        assertSame(his, service.getHisDetail(2L));
    }

}
