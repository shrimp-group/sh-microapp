package com.wkclz.micro.config.client.event;

import lombok.Getter;

import java.util.Set;

/**
 * Description: 配置刷新事件（普通 POJO，Spring 4.2+ payload 事件），携带本次变更的 key 集合；
 * manager 落库并更新快照容器后发布，client 监听刷新 @Value 注入点
 * @author wangkaicun
 */
@Getter
public class ConfigRefreshEvent {

    private final Set<String> keys;

    public ConfigRefreshEvent(Set<String> keys) {
        this.keys = keys;
    }

}
