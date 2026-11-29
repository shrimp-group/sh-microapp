package com.wkclz.micro.report.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.report.bean.dto.ReportDefinitionDto;
import com.wkclz.micro.report.bean.entity.ReportDefinition;
import com.wkclz.micro.report.bean.entity.ReportDefinitionParam;
import com.wkclz.micro.report.bean.entity.ReportDefinitionResult;
import com.wkclz.micro.report.cache.ReportCache;
import com.wkclz.micro.report.helper.ReportSqlHelper;
import com.wkclz.micro.report.mapper.ReportDefinitionParamMapper;
import com.wkclz.micro.report.mapper.ReportDefinitionResultMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import javax.script.ScriptEngine;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 报表执行服务单元测试
 * JS 脚本校验通过注入 mock ScriptEngine 覆盖 false/true/脚本异常三分支，另有无引擎跳过分支
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportExecServiceTest {

    @Mock
    private ReportCache reportCache;
    @Mock
    private ReportSqlHelper reportSqlHelper;
    @Mock
    private ReportDefinitionParamMapper paramMapper;
    @Mock
    private ReportDefinitionResultMapper resultMapper;
    @Mock
    private ScriptEngine scriptEngine;

    @InjectMocks
    private ReportExecService service;

    @AfterEach
    void clearJsEngine() {
        // jsEngine 为类级静态字段，用例结束后还原为 null，避免污染其他用例
        ReflectionTestUtils.setField(ReportExecService.class, "jsEngine", null);
    }

    private ReportDefinition definition() {
        ReportDefinition def = new ReportDefinition();
        def.setReportCode("R001");
        def.setResultType("LIST");
        def.setReportScript("SELECT user_name FROM t");
        def.setReportScriptAutocamel(1);
        return def;
    }

    private ReportDefinitionParam paramDef(String fieldCode, String fieldName, Integer required, String fieldType) {
        ReportDefinitionParam param = new ReportDefinitionParam();
        param.setReportCode("R001");
        param.setFieldCode(fieldCode);
        param.setFieldName(fieldName);
        param.setRequired(required);
        param.setFieldType(fieldType);
        return param;
    }

    // ---------- getReportOptions ----------

    @Test
    void getReportOptionsShouldSortBySortField() {
        ReportDefinition high = new ReportDefinition();
        high.setReportCode("R3");
        high.setSort(5);
        ReportDefinition nullSort = new ReportDefinition();
        nullSort.setReportCode("R1");
        ReportDefinition low = new ReportDefinition();
        low.setReportCode("R2");
        low.setSort(1);
        when(reportCache.getAll()).thenReturn(List.of(high, nullSort, low));

        List<ReportDefinitionDto> options = service.getReportOptions();

        // sort 为 null 按 0 处理，排在最前
        assertEquals("R1", options.get(0).getReportCode());
        assertEquals("R2", options.get(1).getReportCode());
        assertEquals("R3", options.get(2).getReportCode());
    }

    // ---------- getReportInfo ----------

    @Test
    void getReportInfoShouldRejectUnknownReport() {
        when(reportCache.get("MISS")).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.getReportInfo("MISS"));
        assertEquals("报表不存在或未启用: MISS", ex.getMessage());
    }

    @Test
    void getReportInfoShouldAttachParamsAndResults() {
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any())).thenReturn(List.of(paramDef("name", "名称", 0, "string")));
        when(resultMapper.getResultList(any())).thenReturn(List.of(new ReportDefinitionResult()));

        ReportDefinitionDto info = service.getReportInfo("R001");

        assertEquals("R001", info.getReportCode());
        assertEquals(1, info.getParams().size());
        assertEquals(1, info.getResults().size());
    }

    // ---------- execQuery ----------

    @Test
    void execQueryShouldRejectUnknownReport() {
        when(reportCache.get("MISS")).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.execQuery("MISS", null, null, null));
        assertEquals("报表不存在或未启用: MISS", ex.getMessage());
    }

    @Test
    void execQueryShouldRejectMissingRequiredParam() {
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any()))
            .thenReturn(List.of(paramDef("name", "名称", 1, "string")));

        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.execQuery("R001", new HashMap<>(), null, null));
        assertEquals("名称 不能为空", ex.getMessage());
    }

    @Test
    void execQueryShouldRejectBlankRequiredParam() {
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any()))
            .thenReturn(List.of(paramDef("name", "名称", 1, "string")));

        Map<String, Object> params = new HashMap<>();
        params.put("name", "");

        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.execQuery("R001", params, null, null));
        assertEquals("名称 不能为空", ex.getMessage());
    }

    @Test
    void execQueryShouldRejectNonNumericValue() {
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any()))
            .thenReturn(List.of(paramDef("age", "年龄", 0, "number")));

        Map<String, Object> params = new HashMap<>();
        params.put("age", "abc");

        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.execQuery("R001", params, null, null));
        assertEquals("年龄 必须为数字", ex.getMessage());
    }

    @Test
    void execQueryShouldPassNumericValue() {
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any()))
            .thenReturn(List.of(paramDef("age", "年龄", 0, "number")));
        when(reportSqlHelper.sqlExecutor(any(), any(), any(), eq(true), any(), any(), any())).thenReturn(List.of());

        Map<String, Object> params = new HashMap<>();
        params.put("age", "123");

        Object result = service.execQuery("R001", params, 1, 10);

        assertTrue(result instanceof List);
    }

    @Test
    void execQueryShouldAcceptValidDateType() {
        // date 类型仅占位不做后端校验
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any()))
            .thenReturn(List.of(paramDef("day", "日期", 0, "date")));
        when(reportSqlHelper.sqlExecutor(any(), any(), any(), eq(true), any(), any(), any())).thenReturn(List.of());

        Map<String, Object> params = new HashMap<>();
        params.put("day", "2026-01-01");

        Object result = service.execQuery("R001", params, 1, 10);

        assertTrue(result instanceof List);
    }

    @Test
    void execQueryShouldRejectWhenJsScriptEvalFalse() throws Exception {
        // mock 引擎 eval 返回 false → 校验不通过异常（先被 ValidationException catch 再抛出）
        ReportDefinitionParam paramDef = paramDef("age", "年龄", 0, "number");
        paramDef.setValidateScript("value < 10");
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any())).thenReturn(List.of(paramDef));
        when(scriptEngine.eval("value < 10")).thenReturn(Boolean.FALSE);
        ReflectionTestUtils.setField(ReportExecService.class, "jsEngine", scriptEngine);

        Map<String, Object> params = new HashMap<>();
        params.put("age", 20);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.execQuery("R001", params, null, null));
        assertEquals("年龄 校验不通过", ex.getMessage());
    }

    @Test
    void execQueryShouldPassWhenJsScriptEvalTrue() throws Exception {
        ReportDefinitionParam paramDef = paramDef("age", "年龄", 0, "number");
        paramDef.setValidateScript("value < 10");
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any())).thenReturn(List.of(paramDef));
        when(scriptEngine.eval("value < 10")).thenReturn(Boolean.TRUE);
        ReflectionTestUtils.setField(ReportExecService.class, "jsEngine", scriptEngine);
        when(reportSqlHelper.sqlExecutor(any(), any(), any(), eq(true), any(), any(), any())).thenReturn(List.of());

        Map<String, Object> params = new HashMap<>();
        params.put("age", 5);

        Object result = service.execQuery("R001", params, null, null);

        assertTrue(result instanceof List);
    }

    @Test
    void execQueryShouldIgnoreBrokenJsScript() throws Exception {
        // 脚本执行异常 → 被吞掉（log.warn），不影响查询
        ReportDefinitionParam paramDef = paramDef("age", "年龄", 0, "number");
        paramDef.setValidateScript("value <<<");
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any())).thenReturn(List.of(paramDef));
        when(scriptEngine.eval("value <<<")).thenThrow(new RuntimeException("bad script"));
        ReflectionTestUtils.setField(ReportExecService.class, "jsEngine", scriptEngine);
        when(reportSqlHelper.sqlExecutor(any(), any(), any(), eq(true), any(), any(), any())).thenReturn(List.of());

        Map<String, Object> params = new HashMap<>();
        params.put("age", 5);

        Object result = service.execQuery("R001", params, null, null);

        assertTrue(result instanceof List);
    }

    @Test
    void execQueryShouldSkipJsValidationWhenEngineMissing() {
        // jsEngine 为 null（环境无 JS 引擎）时跳过脚本校验
        ReportDefinitionParam paramDef = paramDef("age", "年龄", 0, "number");
        paramDef.setValidateScript("value < 10");
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any())).thenReturn(List.of(paramDef));
        ReflectionTestUtils.setField(ReportExecService.class, "jsEngine", null);
        when(reportSqlHelper.sqlExecutor(any(), any(), any(), eq(true), any(), any(), any())).thenReturn(List.of());

        Map<String, Object> params = new HashMap<>();
        params.put("age", 5);

        Object result = service.execQuery("R001", params, null, null);

        assertTrue(result instanceof List);
    }

    @Test
    void execQueryShouldNormalizeNullParams() {
        // params 为 null 时初始化为空 Map 再校验
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any())).thenReturn(List.of());
        when(reportSqlHelper.sqlExecutor(any(), any(), any(), eq(true), any(), any(), any())).thenReturn(List.of());

        Object result = service.execQuery("R001", null, null, null);

        assertTrue(result instanceof List);
    }

    @Test
    void execQueryShouldUseCustomCountAndDisableCamel() {
        ReportDefinition def = definition();
        def.setReportScriptAutocamel(0);
        def.setReportScriptCountSwitch(1);
        def.setReportScriptCount("SELECT COUNT(*) FROM t");
        def.setResultType("PAGE");
        when(reportCache.get("R001")).thenReturn(def);
        when(paramMapper.getParamList(any())).thenReturn(List.of());
        when(reportSqlHelper.sqlExecutor(eq("PAGE"), eq("SELECT user_name FROM t"), any(), eq(false),
            eq("SELECT COUNT(*) FROM t"), eq(2), eq(5))).thenReturn(PageData.empty());

        Object result = service.execQuery("R001", new HashMap<>(), 2, 5);

        assertTrue(result instanceof PageData);
    }

    // ---------- getReportData ----------

    @Test
    void getReportDataShouldRejectUnknownReport() {
        when(reportCache.get("MISS")).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.getReportData("MISS", null));
    }

    @Test
    void getReportDataShouldReturnSingletonListForObjectType() {
        ReportDefinition def = definition();
        def.setResultType("OBJECT");
        when(reportCache.get("R001")).thenReturn(def);
        when(paramMapper.getParamList(any())).thenReturn(List.of());
        LinkedHashMap<String, Object> row = new LinkedHashMap<>();
        row.put("userName", "tom");
        when(reportSqlHelper.selectList(any(), any(), eq(true))).thenReturn(List.of(row, new LinkedHashMap<>()));

        List<LinkedHashMap<String, Object>> data = service.getReportData("R001", null);

        // OBJECT 类型只取第一条
        assertEquals(1, data.size());
        assertSame(row, data.get(0));
    }

    @Test
    void getReportDataShouldReturnEmptyListForEmptyObjectResult() {
        ReportDefinition def = definition();
        def.setResultType("OBJECT");
        when(reportCache.get("R001")).thenReturn(def);
        when(paramMapper.getParamList(any())).thenReturn(List.of());
        when(reportSqlHelper.selectList(any(), any(), eq(true))).thenReturn(List.of());

        assertTrue(service.getReportData("R001", null).isEmpty());
    }

    @Test
    void getReportDataShouldReturnAllRowsForListType() {
        when(reportCache.get("R001")).thenReturn(definition());
        when(paramMapper.getParamList(any())).thenReturn(List.of());
        when(reportSqlHelper.selectList(any(), any(), eq(true)))
            .thenReturn(List.of(new LinkedHashMap<>(), new LinkedHashMap<>()));

        assertEquals(2, service.getReportData("R001", null).size());
    }

    // ---------- getExportHeaders ----------

    @Test
    void getExportHeadersShouldBuildLinkedMap() {
        ReportDefinitionResult r1 = new ReportDefinitionResult();
        r1.setFieldCode("userName");
        r1.setFieldName("用户名");
        ReportDefinitionResult r2 = new ReportDefinitionResult();
        r2.setFieldCode("age");
        r2.setFieldName("年龄");
        when(resultMapper.getResultList(any())).thenReturn(List.of(r1, r2));

        LinkedHashMap<String, String> headers = service.getExportHeaders("R001");

        assertEquals(2, headers.size());
        assertEquals("用户名", headers.get("userName"));
        assertEquals("年龄", headers.get("age"));
    }

}
