package com.wkclz.micro.flowable.bean.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 流程节点类型（前端节点渲染约定）：
 * START 开始｜APPROVAL 人工审批｜CC 抄送｜GATEWAY 网关｜END 结束｜SERVICE 服务任务（自动执行）｜OTHER 其他元素
 * BPMN 映射见 FlowableNodeConfigService#resolveNodeType
 */
@Getter
@RequiredArgsConstructor
public enum NodeType {

    START("开始"),
    APPROVAL("审批"),
    CC("抄送"),
    GATEWAY("网关"),
    END("结束"),
    SERVICE("服务"),
    OTHER("其他"),
    ;

    /** 中文含义 */
    private final String desc;
}
