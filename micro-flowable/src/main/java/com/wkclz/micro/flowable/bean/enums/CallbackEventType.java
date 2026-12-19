package com.wkclz.micro.flowable.bean.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 回调配置事件订阅类型 */
@Getter
@RequiredArgsConstructor
public enum CallbackEventType {

    ALL("全部事件"),
    PROCESS_END("流程结束"),
    NODE_TRANSITION("节点流转"),
    ;

    /** 中文含义 */
    private final String desc;
}
