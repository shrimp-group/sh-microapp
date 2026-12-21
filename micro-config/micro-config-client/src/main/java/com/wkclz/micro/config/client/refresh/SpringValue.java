package com.wkclz.micro.config.client.refresh;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.lang.reflect.Member;
import java.util.Set;

/**
 * Description: @Value 注入点记录（bean、字段/方法、原始表达式、涉及 key 集合），供刷新监听器重赋值
 * @author wangkaicun
 */
@Getter
@AllArgsConstructor
public class SpringValue {

    private final Object bean;
    private final Member member;
    private final String expression;
    private final Set<String> keys;

}
