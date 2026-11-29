package com.wkclz.micro.fun.engine;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.fun.bean.entity.FunFunction;
import com.wkclz.micro.fun.engine.impl.NonEngineImpl;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 脚本引擎基类单元测试：funReturn 到返回类型的映射分支与默认 exec 抛错
 */
class ScriptEngineTest {

    private ScriptEngine engineOf(String funReturn) {
        FunFunction fun = new FunFunction();
        fun.setFunLanguage("JavaScript");
        fun.setFunCode("sayHello");
        fun.setFunReturn(funReturn);
        return new NonEngineImpl(fun);
    }

    @Test
    void execShouldThrowForNonEngineImpl() {
        // NonEngineImpl 未覆写 exec，命中基类默认实现
        ScriptEngine engine = engineOf(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> engine.exec("x"));
        assertEquals("请使用实现", ex.getMessage());
    }

    @Test
    void constructorShouldMapFunReturnToClass() {
        assertSame(String.class, engineOf("String").getFunReturn());
        assertSame(Integer.class, engineOf("Integer").getFunReturn());
        assertSame(Long.class, engineOf("Long").getFunReturn());
        assertSame(Double.class, engineOf("Double").getFunReturn());
        assertSame(BigDecimal.class, engineOf("BigDecimal").getFunReturn());
        assertNull(engineOf("Float").getFunReturn());
        assertNull(engineOf(null).getFunReturn());
    }

    @Test
    void constructorShouldCopyFunFields() {
        FunFunction fun = new FunFunction();
        fun.setFunLanguage("Groovy");
        fun.setFunCode("sayHello");
        fun.setFunParams("name");
        fun.setFunBody("return name;");
        ScriptEngine engine = new NonEngineImpl(fun);
        assertEquals("Groovy", engine.getFunLanguage());
        assertEquals("sayHello", engine.getFunCode());
        assertEquals("name", engine.getFunParams());
        assertEquals("return name;", engine.getFunBody());
    }
}
