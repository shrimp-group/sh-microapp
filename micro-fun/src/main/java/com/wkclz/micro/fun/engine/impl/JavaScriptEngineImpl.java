package com.wkclz.micro.fun.engine.impl;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.fun.engine.ScriptEngine;
import com.wkclz.micro.fun.bean.entity.FunFunction;
import lombok.extern.slf4j.Slf4j;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Value;

/**
 * @author shrimp
 */
@Slf4j
public class JavaScriptEngineImpl extends ScriptEngine {

    private Context context;

    public JavaScriptEngineImpl(FunFunction fun) {
        super(fun);
        initContext();
    }

    @Override
    public Object exec(String param) {
        log.info("执行 JS 脚本, funCode={}", this.getFunCode());
        if (this.context == null) {
            // 引擎初始化失败的降级场景：执行前拦截并明确报错
            throw ValidationException.of("JS 引擎不可用, funCode: {}", this.getFunCode());
        }
        Value function = this.context.getBindings("js").getMember(this.getFunCode());
        Value result = function.execute(param);
        return result.as(this.getFunReturn());
    }

    private void initContext() {
        String template = """
            function %s(%s) {
              %s
            }
            """;

        String name = this.getFunCode();
        String params = this.getFunParams();
        String body = this.getFunBody();

        if (params == null) {
            params = "";
        }

        this.setScript(String.format(template, name, params, body));
        try {
            Context context = Context.create();
            context.eval("js", this.getScript());
            this.context = context;
        } catch (Exception | Error e) {
            // GraalVM 23.x 与运行 JDK 25 不兼容（truffle 依赖的 sun.misc.Unsafe.ensureClassInitialized 已移除），
            // 引擎不可用时降级：context 保持 null，exec 时明确报错；升级 GraalVM 后恢复（另行设计评审）
            log.error("JS 引擎初始化失败, funCode: {}", this.getFunCode(), e);
        }
    }


    private static FunFunction getDemo() {
        // demo function
        String js = """
            function sayHello(param) {
                return 'Hello, ' + name + '!';
            }
            """;

        FunFunction fun = new FunFunction();
        fun.setFunLanguage("JavaScript");
        fun.setFunCode("sayHello");
        fun.setFunParams("name");
        fun.setFunBody("return 'Hello, ' + name + '!';");
        fun.setFunReturn(String.class.getSimpleName());
        return fun;
    }

    public static void main(String[] args) {
        FunFunction fun = getDemo();
        JavaScriptEngineImpl engine = new JavaScriptEngineImpl(fun);
        Object value = engine.exec("GraalVM, I'm JavaScript");
        log.info("{}", value);
    }


}
