package com.wkclz.micro.report.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.report.bean.dto.ReportDefinitionResultDto;
import com.wkclz.micro.report.bean.entity.ReportDefinitionResult;
import com.wkclz.micro.report.helper.ReportSqlHelper;
import com.wkclz.micro.report.mapper.ReportDefinitionResultMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 报表结果字段服务单元测试
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportDefinitionResultServiceTest {

    @Mock
    private ReportDefinitionResultMapper mapper;
    @Mock
    private ReportSqlHelper reportSqlHelper;

    private ReportDefinitionResultService service;

    @BeforeEach
    void setUp() {
        service = new ReportDefinitionResultService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "reportSqlHelper", reportSqlHelper);
    }

    private ReportDefinitionResult result(String fieldCode) {
        ReportDefinitionResult result = new ReportDefinitionResult();
        result.setReportCode("R001");
        result.setFieldCode(fieldCode);
        return result;
    }

    @Test
    void getResultListShouldDelegateToMapper() {
        ReportDefinitionResult query = new ReportDefinitionResult();
        when(mapper.getResultList(any())).thenReturn(List.of(result("userName")));

        assertEquals(1, service.getResultList("R001").size());
        assertEquals(1, service.getResultList(query).size());
    }

    @Test
    void resultCreateShouldApplyDefaults() {
        when(mapper.insert(any())).thenReturn(1);

        ReportDefinitionResult entity = new ReportDefinitionResult();
        ReportDefinitionResult created = service.resultCreate(entity);

        assertEquals("string", created.getFieldType());
        assertEquals("TEXT", created.getFieldFormType());
        assertEquals(100, created.getWidth());
    }

    @Test
    void resultCreateShouldKeepExplicitValues() {
        when(mapper.insert(any())).thenReturn(1);

        ReportDefinitionResult entity = new ReportDefinitionResult();
        entity.setFieldType("number");
        entity.setFieldFormType("IMAGE");
        entity.setWidth(200);

        ReportDefinitionResult created = service.resultCreate(entity);

        assertEquals("number", created.getFieldType());
        assertEquals("IMAGE", created.getFieldFormType());
        assertEquals(200, created.getWidth());
    }

    @Test
    void resultUpdateShouldDelegateToMapper() {
        when(mapper.updateById(any())).thenReturn(1);

        ReportDefinitionResult entity = result("userName");
        ReportDefinitionResult updated = service.resultUpdate(entity);

        assertSame(entity, updated);
        verify(mapper).updateById(entity);
    }

    @Test
    void resultRemoveShouldDelegateToMapper() {
        when(mapper.deleteByIdEntity(any())).thenReturn(1);

        ReportDefinitionResult entity = result("userName");
        entity.setId(1L);

        assertEquals(1, service.resultRemove(entity));
        verify(mapper).deleteByIdEntity(entity);
    }

    @Test
    void resultsExtractShouldRejectBlankScript() {
        ReportDefinitionResultDto dto = new ReportDefinitionResultDto();
        dto.setReportCode("R001");
        dto.setReportScript(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.resultsExtract(dto));
        assertEquals("SQL脚本不能为空", ex.getMessage());
    }

    @Test
    void resultsExtractShouldReturnExistingWhenNoColumnFound() {
        ReportDefinitionResultDto dto = new ReportDefinitionResultDto();
        dto.setReportCode("R001");
        dto.setReportScript("UPDATE t SET a = 1");
        when(reportSqlHelper.sql2Results("UPDATE t SET a = 1")).thenReturn(List.of());
        when(mapper.getResultList(any())).thenReturn(List.of(result("userName")));

        List<ReportDefinitionResult> result = service.resultsExtract(dto);

        assertEquals(1, result.size());
        assertEquals("userName", result.get(0).getFieldCode());
    }

    @Test
    void resultsExtractShouldMergeExistingAndNewColumnsWithoutCamel() {
        ReportDefinitionResultDto dto = new ReportDefinitionResultDto();
        dto.setReportCode("R001");
        dto.setReportScript("SELECT user_name, age FROM t");
        dto.setReportScriptAutocamel(0);

        when(reportSqlHelper.sql2Results(dto.getReportScript())).thenReturn(List.of("user_name", "age"));
        // 已有 user_name（保留）与 fieldCode 为 null 的记录（跳过）
        ReportDefinitionResult existing = result("user_name");
        ReportDefinitionResult nullCode = new ReportDefinitionResult();
        when(mapper.getResultList(any())).thenReturn(List.of(existing, nullCode));

        List<ReportDefinitionResult> result = service.resultsExtract(dto);

        // 驼峰关闭：新字段按原始列名提取
        assertEquals(2, result.size());
        assertSame(existing, result.get(0));
        assertEquals("age", result.get(1).getFieldCode());
        assertEquals("age", result.get(1).getFieldName());
        assertEquals("string", result.get(1).getFieldType());
        assertEquals("TEXT", result.get(1).getFieldFormType());
        assertEquals(100, result.get(1).getWidth());
        assertEquals(2, result.get(1).getSort());
    }

    @Test
    void resultsExtractShouldConvertToCamelWhenEnabled() {
        ReportDefinitionResultDto dto = new ReportDefinitionResultDto();
        dto.setReportCode("R001");
        dto.setReportScript("SELECT user_name, plain FROM t");
        dto.setReportScriptAutocamel(1);

        when(reportSqlHelper.sql2Results(dto.getReportScript())).thenReturn(List.of("user_name", "plain"));
        when(mapper.getResultList(any())).thenReturn(List.of());

        List<ReportDefinitionResult> result = service.resultsExtract(dto);

        // 驼峰开启：user_name -> userName；无下划线保持原样
        assertEquals("userName", result.get(0).getFieldCode());
        assertEquals("plain", result.get(1).getFieldCode());
    }

}
