package com.wkclz.micro.validate.aop;

import com.wkclz.core.base.R;
import com.wkclz.micro.validate.bean.dto.ValidateRuleDto;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldDto;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.cache.ValidateRuleCache;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ValidateAop 切面单元测试：
 * 覆盖 method+uri 规则匹配、无规则放行、空字段放行、无参拦截、
 * JSONPath 取值（含 "$." 前缀补全）、验证失败拦截与验证通过放行、仅首个参数语义
 */
@ExtendWith(MockitoExtension.class)
class ValidateAopTest {

    @Mock
    private ValidateRuleCache validateRuleCache;
    @Mock
    private ProceedingJoinPoint point;

    private ValidateAop aop;

    @BeforeEach
    void setUp() {
        aop = new ValidateAop();
        ReflectionTestUtils.setField(aop, "objectMapper", new ObjectMapper());
        ReflectionTestUtils.setField(aop, "validateRuleCache", validateRuleCache);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private void mockRequest(String method, String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod(method);
        request.setRequestURI(uri);
        MockHttpServletResponse response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new org.springframework.web.context.request.ServletRequestAttributes(request, response));
    }

    private ValidateRuleDto rule(ValidateRuleFieldDto... fields) {
        ValidateRuleDto rule = new ValidateRuleDto();
        rule.setFields(List.of(fields));
        return rule;
    }

    private ValidateRuleFieldDto field(String fieldCode, ValidateRuleFieldValidatorDto... validators) {
        ValidateRuleFieldDto field = new ValidateRuleFieldDto();
        field.setFieldCode(fieldCode);
        field.setValidators(List.of(validators));
        return field;
    }

    private ValidateRuleFieldValidatorDto validator(String type, String pattern, String msgTemplate) {
        ValidateRuleFieldValidatorDto validator = new ValidateRuleFieldValidatorDto();
        validator.setValidatorType(type);
        validator.setValidatorPattern(pattern);
        validator.setMsgTemplate(msgTemplate);
        return validator;
    }

    private Object arg(String name, Object value) {
        return java.util.Collections.singletonMap(name, value);
    }

    @Test
    void shouldProceedWhenNoRuleMatched() throws Throwable {
        mockRequest("POST", "/micro-validate/x");
        when(validateRuleCache.getValidateRule("POST", "/micro-validate/x")).thenReturn(null);
        when(point.proceed()).thenReturn("ok");

        Object result = aop.doAroundAdvice(point);

        assertEquals("ok", result);
    }

    @Test
    void shouldProceedWhenRuleHasNoFields() throws Throwable {
        mockRequest("POST", "/micro-validate/x");
        ValidateRuleDto emptyRule = new ValidateRuleDto();
        emptyRule.setFields(List.of());
        when(validateRuleCache.getValidateRule(anyString(), anyString())).thenReturn(emptyRule);
        when(point.proceed()).thenReturn("ok");

        Object result = aop.doAroundAdvice(point);

        assertEquals("ok", result);
    }

    @Test
    void shouldRejectWhenNoBusinessArgs() throws Throwable {
        mockRequest("POST", "/micro-validate/x");
        when(validateRuleCache.getValidateRule(anyString(), anyString()))
                .thenReturn(rule(field("$.name", validator("REQUIRED", null, "必填"))));
        // 仅 Servlet/MultipartFile 参数，过滤后无业务参数
        when(point.getArgs()).thenReturn(new Object[]{
                org.mockito.Mockito.mock(HttpServletRequest.class),
                org.mockito.Mockito.mock(HttpServletResponse.class),
                org.mockito.Mockito.mock(MultipartFile.class)
        });

        R<?> result = (R<?>) aop.doAroundAdvice(point);

        assertEquals("参数校验: 未检测到任何参数!", result.getMsg());
        verify(point, never()).proceed();
    }

    @Test
    void shouldSkipFieldWithBlankCodeAndBlankValidators() throws Throwable {
        mockRequest("POST", "/micro-validate/x");
        when(validateRuleCache.getValidateRule(anyString(), anyString())).thenReturn(rule(
                field(null, validator("REQUIRED", null, "必填")),
                field("$.name")
        ));
        when(point.getArgs()).thenReturn(new Object[]{arg("name", "v")});
        when(point.proceed()).thenReturn("ok");

        Object result = aop.doAroundAdvice(point);

        assertEquals("ok", result);
    }

    @Test
    void shouldRejectWhenRequiredValueMissing() throws Throwable {
        mockRequest("POST", "/micro-validate/x");
        when(validateRuleCache.getValidateRule(anyString(), anyString()))
                .thenReturn(rule(field("$.name", validator("REQUIRED", null, "该字段为必填项"))));
        when(point.getArgs()).thenReturn(new Object[]{arg("other", "v")});

        R<?> result = (R<?>) aop.doAroundAdvice(point);

        assertEquals("该字段为必填项", result.getMsg());
        verify(point, never()).proceed();
    }

    @Test
    void shouldCompleteFieldCodeWithDollarPrefix() throws Throwable {
        mockRequest("POST", "/micro-validate/x");
        // fieldCode 不带 "$." 前缀，切面自动补全
        when(validateRuleCache.getValidateRule(anyString(), anyString()))
                .thenReturn(rule(field("user.age", validator("REQUIRED", null, null))));
        when(point.getArgs()).thenReturn(new Object[]{arg("user", java.util.Map.of("age", 18))});
        when(point.proceed()).thenReturn("ok");

        Object result = aop.doAroundAdvice(point);

        assertEquals("ok", result);
    }

    @Test
    void shouldOnlyCheckFirstBusinessArg() throws Throwable {
        mockRequest("POST", "/micro-validate/x");
        when(validateRuleCache.getValidateRule(anyString(), anyString()))
                .thenReturn(rule(field("$.name", validator("REQUIRED", null, null))));
        // 第二个业务参数即使缺失必填值也不校验（仅首个参数语义）
        when(point.getArgs()).thenReturn(new Object[]{arg("name", "v"), arg("name", null)});
        when(point.proceed()).thenReturn("ok");

        Object result = aop.doAroundAdvice(point);

        assertEquals("ok", result);
    }

    @Test
    void shouldRejectWhenArgsNull() throws Throwable {
        mockRequest("POST", "/micro-validate/x");
        when(validateRuleCache.getValidateRule(anyString(), anyString()))
                .thenReturn(rule(field("$.name", validator("REQUIRED", null, "必填"))));
        when(point.getArgs()).thenReturn(null);

        R<?> result = (R<?>) aop.doAroundAdvice(point);

        assertEquals("参数校验: 未检测到任何参数!", result.getMsg());
        verify(point, never()).proceed();
    }

    @Test
    void pointCutShouldBeDeclared() {
        aop.pointCut();
    }

}
