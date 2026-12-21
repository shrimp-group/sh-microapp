package com.wkclz.micro.config.client.refresh;

import com.wkclz.micro.config.client.bean.constant.ConfigConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Member;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Description: @Value 注入点扫描记录器（Bean 初始化后扫描字段与单参方法上的 @Value，代理取目标类），
 * 解析 ${key:default} 占位符记录 SpringValue，供 ConfigRefreshListener 刷新
 * @author wangkaicun
 */
@Slf4j
@Component
public class ConfigValueProcessor implements BeanPostProcessor {

    private static final Pattern PLACEHOLDER = Pattern.compile(ConfigConstants.PLACEHOLDER_REGEX);

    private final List<SpringValue> springValues = new CopyOnWriteArrayList<>();

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        // processor 自身不扫描
        if (bean == this) {
            return bean;
        }
        Class<?> targetClass = AopUtils.getTargetClass(bean);
        ReflectionUtils.doWithFields(targetClass, field -> {
            Value annotation = AnnotatedElementUtils.findMergedAnnotation(field, Value.class);
            if (annotation != null) {
                record(bean, beanName, field, annotation.value());
            }
        });
        ReflectionUtils.doWithMethods(targetClass, method -> {
            Value annotation = AnnotatedElementUtils.findMergedAnnotation(method, Value.class);
            if (annotation != null && method.getParameterCount() == 1) {
                record(bean, beanName, method, annotation.value());
            }
        });
        return bean;
    }

    /**
     * 记录注入点，无占位符的表达式（纯常量/SpEL）不参与刷新
     */
    private void record(Object bean, String beanName, Member member, String expression) {
        Set<String> keys = extractKeys(expression);
        if (keys.isEmpty()) {
            return;
        }
        springValues.add(new SpringValue(bean, member, expression, keys));
        log.info("@Value 注入点注册: bean={}, keys={}", beanName, keys);
    }

    /**
     * 提取表达式内全部占位符 key（取首个冒号前的部分，去掉默认值）
     */
    static Set<String> extractKeys(String expression) {
        Matcher matcher = PLACEHOLDER.matcher(expression);
        Set<String> keys = new LinkedHashSet<>();
        while (matcher.find()) {
            keys.add(matcher.group(1).split(":", 2)[0].trim());
        }
        return keys;
    }

    /**
     * 已记录的注入点（只读视图），刷新监听器遍历
     */
    List<SpringValue> springValues() {
        return Collections.unmodifiableList(springValues);
    }

}
