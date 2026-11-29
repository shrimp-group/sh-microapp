package com.wkclz.micro.report.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.report.bean.dto.ReportDefinitionDto;
import com.wkclz.micro.report.bean.entity.ReportDefinition;
import com.wkclz.micro.report.bean.entity.ReportDefinitionHis;
import com.wkclz.micro.report.cache.ReportCache;
import com.wkclz.micro.report.helper.ReportSqlHelper;
import com.wkclz.micro.report.mapper.ReportDefinitionHisMapper;
import com.wkclz.micro.report.mapper.ReportDefinitionMapper;
import com.wkclz.micro.report.mapper.ReportDefinitionParamMapper;
import com.wkclz.micro.report.mapper.ReportDefinitionResultMapper;
import com.github.pagehelper.Page;
import com.wkclz.spring.helper.SnowflakeHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表定义服务单元测试
 * BaseService 泛型 mapper 字段通过 ReflectionTestUtils 手动注入
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportDefinitionServiceTest {

    @Mock
    private ReportDefinitionMapper mapper;
    @Mock
    private ReportDefinitionHisMapper hisMapper;
    @Mock
    private ReportDefinitionParamMapper paramMapper;
    @Mock
    private ReportDefinitionResultMapper resultMapper;
    @Mock
    private ReportCache reportCache;
    @Mock
    private ReportSqlHelper reportSqlHelper;

    private ReportDefinitionService service;

    @BeforeEach
    void setUp() {
        service = new ReportDefinitionService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "hisMapper", hisMapper);
        ReflectionTestUtils.setField(service, "paramMapper", paramMapper);
        ReflectionTestUtils.setField(service, "resultMapper", resultMapper);
        ReflectionTestUtils.setField(service, "reportCache", reportCache);
        ReflectionTestUtils.setField(service, "reportSqlHelper", reportSqlHelper);
    }

    private ReportDefinition definition() {
        ReportDefinition def = new ReportDefinition();
        def.setId(1L);
        def.setReportCode("R001");
        def.setReportName("报表1");
        return def;
    }

    @Test
    void getDefinitionPageShouldReturnPageData() {
        Page<ReportDefinitionDto> page = new Page<>(1, 10);
        page.setTotal(2);
        page.add(new ReportDefinitionDto());
        page.add(new ReportDefinitionDto());

        when(mapper.getDefinitionList(any())).thenReturn(page);

        PageData<ReportDefinitionDto> result = service.getDefinitionPage(new ReportDefinition());

        assertEquals(2, result.getRecords().size());
        assertEquals(2L, result.getTotal());
    }

    @Test
    void getDefinitionDetailShouldDelegateToMapper() {
        ReportDefinition def = definition();
        when(mapper.selectById(1L)).thenReturn(def);

        assertSame(def, service.getDefinitionDetail(1L));
    }

    @Test
    void definitionCreateShouldApplyDefaultsAndWriteHistory() {
        try (MockedStatic<SnowflakeHelper> snowflake = mockStatic(SnowflakeHelper.class)) {
            snowflake.when(SnowflakeHelper::getSnowflakeId).thenReturn(123456789L);
            when(mapper.insert(any())).thenReturn(1);
            when(hisMapper.insert(any())).thenReturn(1);

            ReportDefinition entity = new ReportDefinition();
            // reportCode 为空时自动生成，其余字段取默认值
            ReportDefinition created = service.definitionCreate(entity);

            assertEquals("rpt_123456789", created.getReportCode());
            assertEquals("PAGE", created.getResultType());
            assertEquals(1, created.getEnableFlag());
            assertEquals(0, created.getReportScriptCountSwitch());
            assertEquals(1, created.getReportScriptAutocamel());
            verify(hisMapper).insert(any(ReportDefinitionHis.class));
            verify(reportCache).clearCache();
        }
    }

    @Test
    void definitionCreateShouldKeepExplicitValues() {
        try (MockedStatic<SnowflakeHelper> snowflake = mockStatic(SnowflakeHelper.class)) {
            when(mapper.insert(any())).thenReturn(1);
            when(hisMapper.insert(any())).thenReturn(1);

            ReportDefinition entity = new ReportDefinition();
            entity.setReportCode("R100");
            entity.setResultType("LIST");
            entity.setEnableFlag(0);
            entity.setReportScriptCountSwitch(1);
            entity.setReportScriptAutocamel(0);

            ReportDefinition created = service.definitionCreate(entity);

            assertEquals("R100", created.getReportCode());
            assertEquals("LIST", created.getResultType());
            assertEquals(0, created.getEnableFlag());
            assertEquals(1, created.getReportScriptCountSwitch());
            assertEquals(0, created.getReportScriptAutocamel());
        }
    }

    @Test
    void definitionUpdateShouldCascadeReportCodeChange() {
        ReportDefinition existing = definition();
        existing.setReportCode("R001");
        ReportDefinition updated = definition();
        updated.setReportCode("R002");

        // 两次 selectById：校验阶段返回 existing，更新后回查返回 updated
        when(mapper.selectById(1L)).thenReturn(existing, updated);
        when(mapper.updateById(any())).thenReturn(1);
        when(hisMapper.insert(any())).thenReturn(1);

        ReportDefinition entity = definition();
        entity.setReportCode("R002");

        ReportDefinition result = service.definitionUpdate(entity);

        assertEquals("R002", result.getReportCode());
        verify(paramMapper).updateReportCodeBatch("R001", "R002");
        verify(resultMapper).updateReportCodeBatch("R001", "R002");
        verify(reportCache).clearCache();
    }

    @Test
    void definitionUpdateShouldSkipCascadeWhenCodeUnchanged() {
        ReportDefinition existing = definition();
        ReportDefinition updated = definition();

        when(mapper.selectById(1L)).thenReturn(existing, updated);
        when(mapper.updateById(any())).thenReturn(1);
        when(hisMapper.insert(any())).thenReturn(1);

        ReportDefinition entity = definition();

        ReportDefinition result = service.definitionUpdate(entity);

        assertEquals("R001", result.getReportCode());
        verify(paramMapper, org.mockito.Mockito.never()).updateReportCodeBatch(anyString(), anyString());
        verify(resultMapper, org.mockito.Mockito.never()).updateReportCodeBatch(anyString(), anyString());
    }

    @Test
    void definitionUpdateShouldRejectMissingEntity() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.definitionUpdate(definition()));
        assertEquals("数据不存在", ex.getMessage());
    }

    @Test
    void definitionRemoveShouldCascadeDelete() {
        ReportDefinition existing = definition();
        when(mapper.selectById(1L)).thenReturn(existing);
        when(mapper.deleteByIdEntity(any())).thenReturn(1);

        Integer result = service.definitionRemove(definition());

        assertEquals(1, result);
        verify(paramMapper).deleteByReportCode("R001");
        verify(resultMapper).deleteByReportCode("R001");
        verify(reportCache).clearCache();
    }

    @Test
    void definitionRemoveShouldRejectMissingEntity() {
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.definitionRemove(definition()));
        assertEquals("数据不存在", ex.getMessage());
    }

    @Test
    void definitionTestShouldForwardArguments() {
        // autocamel=1 与 countSwitch=1 时启用驼峰与自定义 COUNT
        Map<String, Object> params = Map.of("name", "tom");
        when(reportSqlHelper.sqlExecutor(eq("PAGE"), eq("SELECT 1"), eq(params), eq(true),
            eq("SELECT COUNT(*) FROM t"), eq(1), eq(10))).thenReturn("ok");

        Object result = service.definitionTest("R001", "PAGE", "SELECT 1", "SELECT COUNT(*) FROM t",
            1, 1, 1, 10, params);

        assertEquals("ok", result);
    }

    @Test
    void definitionTestShouldDisableCountAndCamelBySwitch() {
        // countSwitch=0 时 countSql 传 null；autocamel=0 时 toCamel 为 false
        when(reportSqlHelper.sqlExecutor(eq("LIST"), eq("SELECT 1"), any(),
            eq(false), isNull(), anyInt(), anyInt())).thenReturn("ok");

        Object result = service.definitionTest("R001", "LIST", "SELECT 1", "SELECT COUNT(*) FROM t",
            0, 0, 1, 10, null);

        assertEquals("ok", result);
    }

    @Test
    void definitionTestShouldHandleNullSwitches() {
        // 开关为 null 时 toCamel=false、countSql=null
        when(reportSqlHelper.sqlExecutor(eq("LIST"), eq("SELECT 1"), any(),
            eq(false), isNull(), anyInt(), anyInt())).thenReturn("ok");

        Object result = service.definitionTest("R001", "LIST", "SELECT 1", null, null, null, 1, 10, null);

        assertEquals("ok", result);
    }

}
