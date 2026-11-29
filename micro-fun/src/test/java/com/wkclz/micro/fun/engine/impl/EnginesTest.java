package com.wkclz.micro.fun.engine.impl;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.fun.bean.entity.FunFunction;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Value;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 多语言脚本引擎单元测试。
 * JS/Python/Ruby 在当前 JDK 25 下 GraalVM 23.x 初始化必然失败（见 main 内注释），
 * 验证降级构造与不可用拦截；真实执行路径通过注入 mock Context/Value 覆盖；
 * Groovy/QLExpress 为普通 Java 实现，真实执行覆盖。
 */
class EnginesTest {

    private FunFunction fun(String language, String code, String params, String body, String rt) {
        FunFunction fun = new FunFunction();
        fun.setFunLanguage(language);
        fun.setFunCode(code);
        fun.setFunParams(params);
        fun.setFunBody(body);
        fun.setFunReturn(rt);
        return fun;
    }

    // ---------- JS ----------

    @Test
    void jsShouldDegradeAndRejectExecWhenEngineUnavailable() {
        // 当前 JDK 25 下 GraalVM 23.x Context.create 必然失败，验证降级为不可执行引擎；funParams 传 null 覆盖空参分支
        JavaScriptEngineImpl engine = new JavaScriptEngineImpl(
            fun("JavaScript", "sayHello", null, "return name;", "String"));
        assertNotNull(engine.getScript());
        ValidationException ex = assertThrows(ValidationException.class, () -> engine.exec("x"));
        assertTrue(ex.getMessage().contains("JS 引擎不可用"));
    }

    @Test
    void jsShouldExecWithInjectedContext() {
        JavaScriptEngineImpl engine = new JavaScriptEngineImpl(
            fun("JavaScript", "sayHello", "name", "return 'Hello, ' + name + '!';", "String"));
        Context context = mock(Context.class);
        Value bindings = mock(Value.class);
        Value function = mock(Value.class);
        Value result = mock(Value.class);
        when(context.getBindings("js")).thenReturn(bindings);
        when(bindings.getMember("sayHello")).thenReturn(function);
        when(function.execute("JS")).thenReturn(result);
        when(result.as(String.class)).thenReturn("Hello, JS!");
        ReflectionTestUtils.setField(engine, "context", context);

        assertEquals("Hello, JS!", engine.exec("JS"));
    }

    @Test
    void jsShouldInitContextWhenEngineAvailable() {
        // mockStatic 模拟引擎可用（升级 GraalVM 后的真实路径）：覆盖 Context 创建/脚本装载成功分支
        try (MockedStatic<Context> mocked = mockStatic(Context.class)) {
            Context context = mock(Context.class);
            mocked.when(Context::create).thenReturn(context);
            JavaScriptEngineImpl engine = new JavaScriptEngineImpl(
                fun("JavaScript", "sayHello", "name", "return 'Hello, ' + name + '!';", "String"));
            assertNotNull(engine.getScript());
            mocked.verify(Context::create);
        }
    }

    // ---------- Python ----------

    @Test
    void pythonShouldDegradeAndRejectExecWhenEngineUnavailable() {
        PythonEngineImpl engine = new PythonEngineImpl(
            fun("Python", "sayHello", null, "return name", "String"));
        assertNotNull(engine.getScript());
        ValidationException ex = assertThrows(ValidationException.class, () -> engine.exec("x"));
        assertTrue(ex.getMessage().contains("Python 引擎不可用"));
    }

    @Test
    void pythonShouldExecWithInjectedContext() {
        PythonEngineImpl engine = new PythonEngineImpl(
            fun("Python", "sayHello", "name", "return name", "String"));
        Context context = mock(Context.class);
        Value bindings = mock(Value.class);
        Value function = mock(Value.class);
        Value result = mock(Value.class);
        when(context.getBindings("python")).thenReturn(bindings);
        when(bindings.getMember("sayHello")).thenReturn(function);
        when(function.execute("PY")).thenReturn(result);
        when(result.as(String.class)).thenReturn("Hello, PY!");
        ReflectionTestUtils.setField(engine, "context", context);

        assertEquals("Hello, PY!", engine.exec("PY"));
    }

    @Test
    void pythonShouldInitContextWhenEngineAvailable() {
        try (MockedStatic<Context> mocked = mockStatic(Context.class)) {
            Context context = mock(Context.class);
            mocked.when(Context::create).thenReturn(context);
            PythonEngineImpl engine = new PythonEngineImpl(
                fun("Python", "sayHello", "name", "return name", "String"));
            assertNotNull(engine.getScript());
            mocked.verify(Context::create);
        }
    }

    // ---------- Ruby ----------

    @Test
    void rubyShouldDegradeAndRejectExecWhenEngineUnavailable() {
        RubyEngineImpl engine = new RubyEngineImpl(
            fun("Ruby", "sayHello", null, "return name", "String"));
        assertNotNull(engine.getScript());
        ValidationException ex = assertThrows(ValidationException.class, () -> engine.exec("x"));
        assertTrue(ex.getMessage().contains("Ruby 引擎不可用"));
    }

    @Test
    void rubyShouldExecWithInjectedContext() {
        RubyEngineImpl engine = new RubyEngineImpl(
            fun("Ruby", "sayHello", "name", "return name", "String"));
        Context context = mock(Context.class);
        Value bindings = mock(Value.class);
        Value function = mock(Value.class);
        Value result = mock(Value.class);
        when(context.getBindings("ruby")).thenReturn(bindings);
        when(bindings.getMember("sayHello")).thenReturn(function);
        when(function.execute("RB")).thenReturn(result);
        when(result.as(String.class)).thenReturn("Hello, RB!");
        ReflectionTestUtils.setField(engine, "context", context);

        assertEquals("Hello, RB!", engine.exec("RB"));
    }

    @Test
    void rubyShouldInitContextWhenEngineAvailable() {
        try (MockedStatic<Context> mocked = mockStatic(Context.class)) {
            Context context = mock(Context.class);
            mocked.when(Context::create).thenReturn(context);
            RubyEngineImpl engine = new RubyEngineImpl(
                fun("Ruby", "sayHello", "name", "return name", "String"));
            assertNotNull(engine.getScript());
            mocked.verify(Context::create);
        }
    }

    // ---------- Groovy（真实执行） ----------

    @Test
    void groovyShouldExecScript() {
        GroovyEngineImpl engine = new GroovyEngineImpl(
            fun("Groovy", "sayHello", "name", "return 'Hello, ' + name + '!'", "String"));
        assertEquals("Hello, GV!", engine.exec("GV"));
    }

    @Test
    void groovyMainShouldRunDemo() {
        assertDoesNotThrow(() -> GroovyEngineImpl.main(new String[0]));
    }

    // ---------- QLExpress（真实执行） ----------

    @Test
    void qlExpressShouldExecScript() {
        QLExpressEngineImpl engine = new QLExpressEngineImpl(
            fun("QLExpress", "sayHello", "param", "param + \" World!\"", "String"));
        assertEquals("QL World!", engine.exec("QL"));
    }

    @Test
    void qlExpressShouldWrapExecutionFailure() {
        // 表达式运行时异常：包装为 RuntimeException 抛出
        QLExpressEngineImpl engine = new QLExpressEngineImpl(
            fun("QLExpress", "sayHello", "param", "\"abc\".substring(100)", "String"));
        RuntimeException ex = assertThrows(RuntimeException.class, () -> engine.exec("QL"));
        assertEquals("Failed to execute QLExpress script", ex.getMessage());
    }

    @Test
    void qlExpressMainShouldRunDemo() {
        assertDoesNotThrow(() -> QLExpressEngineImpl.main(new String[0]));
    }
}
