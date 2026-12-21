package com.wkclz.micro.config.client.refresh;

import com.wkclz.micro.config.client.event.ConfigRefreshEvent;
import com.wkclz.micro.config.client.service.ConfigSnapshotReloader;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.event.EventListener;
import org.springframework.core.convert.ConversionService;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.stereotype.Component;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Set;

/**
 * Description: 配置刷新监听器：收到"配置已变更"信号后经重拉器查库 diff 出变更 keys，
 * 再按 keys 交集刷新 @Value 注入点（轮询兜底共用 refresh）；
 * 快照与 Environment 已由重拉器 loadAll 更新，命中的 SpringValue 经 resolveEmbeddedValue 重新解析
 * 并类型转换后赋值；已删除 key 的默认值占位符解析时自动回退 default；单条失败 log.error 不中断其余条目
 * @author wangkaicun
 */
@Slf4j
@Component
public class ConfigRefreshListener implements ApplicationContextAware {

    @Resource
    private ConfigSnapshotReloader reloader;
    @Resource
    private ConfigValueProcessor processor;

    private ConfigurableBeanFactory beanFactory;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.beanFactory = (ConfigurableBeanFactory) applicationContext.getAutowireCapableBeanFactory();
    }

    @EventListener
    public void onRefresh(ConfigRefreshEvent event) {
        log.info("收到配置刷新信号");
        refresh(reloader.reload());
    }

    /**
     * 按变更 keys 交集刷新命中的 @Value 注入点（事件触发与轮询兜底共用）；keys 为空直接返回
     */
    public void refresh(Set<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        for (SpringValue springValue : processor.springValues()) {
            if (Collections.disjoint(springValue.getKeys(), keys)) {
                continue;
            }
            refresh(springValue);
        }
    }

    /**
     * 单条注入点刷新：解析 → 转换 → 反射赋值，AOP 代理对单例 target 赋值
     */
    private void refresh(SpringValue springValue) {
        try {
            String resolved = beanFactory.resolveEmbeddedValue(springValue.getExpression());
            Object value = convert(resolved, targetType(springValue.getMember()));
            assign(springValue, value);
            log.info("@Value 刷新完成: keys={}", springValue.getKeys());
        } catch (Exception e) {
            log.error("@Value 刷新失败: bean={}, keys={}",
                springValue.getBean().getClass().getSimpleName(), springValue.getKeys(), e);
        }
    }

    private Object convert(String value, Class<?> targetType) {
        ConversionService service = beanFactory.getConversionService();
        ConversionService conversionService = service != null ? service : DefaultConversionService.getSharedInstance();
        return conversionService.convert(value, targetType);
    }

    private Class<?> targetType(Member member) {
        if (member instanceof Method method) {
            return method.getParameterTypes()[0];
        }
        return ((Field) member).getType();
    }

    private void assign(SpringValue springValue, Object value) throws Exception {
        Member member = springValue.getMember();
        Object target = AopProxyUtils.getSingletonTarget(springValue.getBean());
        if (target == null) {
            target = springValue.getBean();
        }
        if (member instanceof Field field) {
            ReflectionUtils.makeAccessible(field);
            field.set(target, value);
        } else {
            Method method = (Method) member;
            ReflectionUtils.makeAccessible(method);
            method.invoke(target, value);
        }
    }

}
