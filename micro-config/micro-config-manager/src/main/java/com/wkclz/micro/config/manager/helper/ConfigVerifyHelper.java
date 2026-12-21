package com.wkclz.micro.config.manager.helper;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.config.manager.bean.entity.ConfigItem;
import lombok.extern.slf4j.Slf4j;
import org.springframework.expression.Expression;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.SpelParseException;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.util.regex.PatternSyntaxException;

/**
 * Description: 配置值校验链（非空 → 正则 → SpEL 函数）。
 * SpEL 采用 StandardEvaluationContext（SimpleEvaluationContext 不支持 #value.length() 等方法调用），
 * 不设置 root 对象与 bean 解析器，变量仅注入 #value，限制表达式攻击面
 * @author wangkaicun
 */
@Slf4j
@Component
public class ConfigVerifyHelper {

    private final ExpressionParser parser = new SpelExpressionParser();

    /**
     * 校验链执行：nullable=0 且值为空拒绝；空值跳过正则/函数校验；正则不匹配拒绝；SpEL 结果须为 Boolean.TRUE
     */
    public void verify(ConfigItem item, String newValue) {
        String key = item.getConfigKey();
        if (Integer.valueOf(0).equals(item.getNullable()) && (newValue == null || newValue.isBlank())) {
            log.error("配置值非空校验失败, configKey={}", key);
            throw ValidationException.of("配置[{}]不可为空", key);
        }
        if (newValue == null || newValue.isBlank()) {
            return;
        }
        verifyRegex(item, key, newValue);
        verifyFun(item, key, newValue);
    }

    /**
     * 正则校验：正则语法非法转 ValidationException
     */
    private void verifyRegex(ConfigItem item, String key, String value) {
        String regex = item.getVerifyRegex();
        if (regex == null || regex.isBlank()) {
            return;
        }
        try {
            if (!value.matches(regex)) {
                log.error("配置值正则校验失败, configKey={}, regex={}", key, regex);
                throw ValidationException.of("配置[{}]不满足正则校验", key);
            }
        } catch (PatternSyntaxException e) {
            log.error("配置正则表达式非法, configKey={}, regex={}", key, regex, e);
            throw ValidationException.of("配置[{}]正则表达式非法", key);
        }
    }

    /**
     * SpEL 函数校验：解析语法非法转"验证函数非法"；执行异常/非 Boolean/false 均视为未通过
     */
    private void verifyFun(ConfigItem item, String key, String value) {
        String fun = item.getVerifyFun();
        if (fun == null || fun.isBlank()) {
            return;
        }
        Expression expression;
        try {
            expression = parser.parseExpression(fun);
        } catch (SpelParseException e) {
            log.error("配置验证函数语法非法, configKey={}, verifyFun={}", key, fun);
            throw ValidationException.of("配置[{}]验证函数非法", key);
        }
        Object result;
        try {
            StandardEvaluationContext context = new StandardEvaluationContext();
            context.setVariable("value", value);
            result = expression.getValue(context);
        } catch (RuntimeException e) {
            // EvaluationException 与被调方法抛出的运行时异常均视为未通过
            log.error("配置验证函数执行失败, configKey={}, verifyFun={}", key, fun);
            throw ValidationException.of("配置[{}]不满足函数校验", key);
        }
        if (!(result instanceof Boolean pass) || !pass) {
            log.error("配置值函数校验未通过, configKey={}, result={}", key, result);
            throw ValidationException.of("配置[{}]不满足函数校验", key);
        }
    }

}
