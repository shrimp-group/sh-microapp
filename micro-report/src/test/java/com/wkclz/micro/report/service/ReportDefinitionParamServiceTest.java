package com.wkclz.micro.report.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.report.bean.dto.ReportDefinitionParamDto;
import com.wkclz.micro.report.bean.entity.ReportDefinitionParam;
import com.wkclz.micro.report.helper.ReportSqlHelper;
import com.wkclz.micro.report.mapper.ReportDefinitionParamMapper;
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
 * 报表参数服务单元测试
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportDefinitionParamServiceTest {

    @Mock
    private ReportDefinitionParamMapper mapper;
    @Mock
    private ReportSqlHelper reportSqlHelper;

    private ReportDefinitionParamService service;

    @BeforeEach
    void setUp() {
        service = new ReportDefinitionParamService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "reportSqlHelper", reportSqlHelper);
    }

    private ReportDefinitionParam param(String fieldCode) {
        ReportDefinitionParam param = new ReportDefinitionParam();
        param.setReportCode("R001");
        param.setFieldCode(fieldCode);
        return param;
    }

    @Test
    void getParamListShouldDelegateToMapper() {
        ReportDefinitionParam query = new ReportDefinitionParam();
        when(mapper.getParamList(any())).thenReturn(List.of(param("name")));

        assertEquals(1, service.getParamList("R001").size());
        assertEquals(1, service.getParamList(query).size());
        verify(mapper, org.mockito.Mockito.times(2)).getParamList(any());
    }

    @Test
    void paramCreateShouldApplyDefaults() {
        when(mapper.insert(any())).thenReturn(1);

        ReportDefinitionParam entity = new ReportDefinitionParam();
        ReportDefinitionParam created = service.paramCreate(entity);

        assertEquals("string", created.getFieldType());
        assertEquals("TEXT", created.getFieldFormType());
        assertEquals(0, created.getRequired());
    }

    @Test
    void paramCreateShouldKeepExplicitValues() {
        when(mapper.insert(any())).thenReturn(1);

        ReportDefinitionParam entity = new ReportDefinitionParam();
        entity.setFieldType("number");
        entity.setFieldFormType("SELECT");
        entity.setRequired(1);

        ReportDefinitionParam created = service.paramCreate(entity);

        assertEquals("number", created.getFieldType());
        assertEquals("SELECT", created.getFieldFormType());
        assertEquals(1, created.getRequired());
    }

    @Test
    void paramUpdateShouldDelegateToMapper() {
        when(mapper.updateById(any())).thenReturn(1);

        ReportDefinitionParam entity = param("name");
        ReportDefinitionParam result = service.paramUpdate(entity);

        assertSame(entity, result);
        verify(mapper).updateById(entity);
    }

    @Test
    void paramRemoveShouldDelegateToMapper() {
        when(mapper.deleteByIdEntity(any())).thenReturn(1);

        ReportDefinitionParam entity = param("name");
        entity.setId(1L);

        assertEquals(1, service.paramRemove(entity));
        verify(mapper).deleteByIdEntity(entity);
    }

    @Test
    void paramsExtractShouldRejectBlankScript() {
        ReportDefinitionParamDto dto = new ReportDefinitionParamDto();
        dto.setReportCode("R001");
        dto.setReportScript(" ");

        ValidationException ex = assertThrows(ValidationException.class, () -> service.paramsExtract(dto));
        assertEquals("SQL脚本不能为空", ex.getMessage());
    }

    @Test
    void paramsExtractShouldReturnExistingWhenNoParamFound() {
        ReportDefinitionParamDto dto = new ReportDefinitionParamDto();
        dto.setReportCode("R001");
        dto.setReportScript("SELECT 1 FROM t");
        when(reportSqlHelper.sql2Params("SELECT 1 FROM t")).thenReturn(List.of());
        when(mapper.getParamList(any())).thenReturn(List.of(param("name")));

        List<ReportDefinitionParam> result = service.paramsExtract(dto);

        assertEquals(1, result.size());
        assertEquals("name", result.get(0).getFieldCode());
    }

    @Test
    void paramsExtractShouldMergeExistingAndNewParams() {
        ReportDefinitionParamDto dto = new ReportDefinitionParamDto();
        dto.setReportCode("R001");
        dto.setReportScript("SELECT * FROM t WHERE a = #{name} AND b = #{startDate}");

        when(reportSqlHelper.sql2Params(dto.getReportScript())).thenReturn(List.of("name", "startDate", "newParam"));
        // 已有参数：name（保留）、fieldCode 为 null（跳过）
        ReportDefinitionParam existing = param("name");
        ReportDefinitionParam nullCode = new ReportDefinitionParam();
        when(mapper.getParamList(any())).thenReturn(List.of(existing, nullCode));

        List<ReportDefinitionParam> result = service.paramsExtract(dto);

        // 已有 name 保持在前，新提取 startDate/newParam 依次追加，fieldCode 为 null 的已有参数被丢弃
        assertEquals(3, result.size());
        assertSame(existing, result.get(0));
        assertEquals("startDate", result.get(1).getFieldCode());
        assertEquals("startDate", result.get(1).getFieldName());
        assertEquals("string", result.get(1).getFieldType());
        assertEquals("TEXT", result.get(1).getFieldFormType());
        assertEquals(0, result.get(1).getRequired());
        assertEquals(2, result.get(1).getSort());
        assertEquals("newParam", result.get(2).getFieldCode());
        assertEquals(3, result.get(2).getSort());
    }

}
