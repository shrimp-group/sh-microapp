package com.wkclz.micro.fun.engine;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.fun.bean.entity.FunFunction;
import com.wkclz.micro.fun.engine.impl.GroovyEngineImpl;
import com.wkclz.micro.fun.engine.impl.JavaScriptEngineImpl;
import com.wkclz.micro.fun.engine.impl.QLExpressEngineImpl;
import com.wkclz.micro.fun.engine.impl.RubyEngineImpl;
import com.wkclz.micro.fun.engine.impl.PythonEngineImpl;
import com.wkclz.micro.fun.service.FunFunctionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 脚本服务单元测试：函数名校验、函数缺失降级、引擎缓存与多语言分发
 */
@ExtendWith(MockitoExtension.class)
class ScriptServiceTest {

    @Mock
    private FunFunctionService funFunctionService;

    @InjectMocks
    private ScriptService scriptService;

    private FunFunction fun(String language, String funCode) {
        FunFunction fun = new FunFunction();
        fun.setFunLanguage(language);
        fun.setFunCode(funCode);
        fun.setFunParams("name");
        fun.setFunBody("return name;");
        fun.setFunReturn("String");
        return fun;
    }

    @Test
    void getEngineShouldRejectBlankFunCode() {
        ValidationException ex1 = assertThrows(ValidationException.class, () -> scriptService.getEngine(null));
        assertEquals("请指定函数名！", ex1.getMessage());
        ValidationException ex2 = assertThrows(ValidationException.class, () -> scriptService.getEngine(" "));
        assertEquals("请指定函数名！", ex2.getMessage());
    }

    @Test
    void getEngineShouldThrowWhenFunctionMissing() {
        // 函数不存在时降级为 NonEngineImpl（无函数体），提示不存在此函数
        when(funFunctionService.getFunction("svc-missing")).thenReturn(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> scriptService.getEngine("svc-missing"));
        assertTrue(ex.getMessage().contains("不存在此函数"));
    }

    @Test
    void getEngineShouldCacheEnginePerFunCode() {
        when(funFunctionService.getFunction("svc-js")).thenReturn(fun("JavaScript", "svc-js"));
        ScriptEngine first = scriptService.getEngine("svc-js");
        ScriptEngine second = scriptService.getEngine("svc-js");
        assertInstanceOf(JavaScriptEngineImpl.class, first);
        assertSame(first, second);
        verify(funFunctionService, times(1)).getFunction("svc-js");
    }

    @Test
    void getEngineTestShouldRejectInvalidFun() {
        ValidationException ex1 = assertThrows(ValidationException.class, () -> scriptService.getEngineTest(null));
        assertEquals("请指定函数名！", ex1.getMessage());
        FunFunction blank = fun("JavaScript", " ");
        ValidationException ex2 = assertThrows(ValidationException.class, () -> scriptService.getEngineTest(blank));
        assertEquals("请指定函数名！", ex2.getMessage());
    }

    @Test
    void getEngineTestShouldDispatchAllLanguages() {
        assertInstanceOf(JavaScriptEngineImpl.class, scriptService.getEngineTest(fun("JavaScript", "t-js")));
        assertInstanceOf(GroovyEngineImpl.class, scriptService.getEngineTest(fun("Groovy", "t-groovy")));
        assertInstanceOf(QLExpressEngineImpl.class, scriptService.getEngineTest(fun("QLExpress", "t-ql")));
        assertInstanceOf(PythonEngineImpl.class, scriptService.getEngineTest(fun("Python", "t-python")));
        assertInstanceOf(RubyEngineImpl.class, scriptService.getEngineTest(fun("Ruby", "t-ruby")));
        FunFunction unsupported = fun("Lua", "t-lua");
        ValidationException ex = assertThrows(ValidationException.class, () -> scriptService.getEngineTest(unsupported));
        assertTrue(ex.getMessage().contains("暂不支持的语言"));
    }
}
