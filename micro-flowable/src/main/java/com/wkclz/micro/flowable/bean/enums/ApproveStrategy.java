package com.wkclz.micro.flowable.bean.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 节点审批策略（部署时由 sh-flowable-server 按策略改写 BPMN 多实例配置）：
 * SINGLE 单审批人｜COUNTERSIGN_ALL 会签-全员通过｜COUNTERSIGN_RATIO 会签-按比例通过｜
 * OR_SIGN 或签-任一人通过｜SEQUENTIAL 依次审批（顺序多实例逐个产生待办）
 */
@Getter
@RequiredArgsConstructor
public enum ApproveStrategy {

    SINGLE("单审批人"),
    COUNTERSIGN_ALL("会签-全员通过"),
    COUNTERSIGN_RATIO("会签-按比例通过"),
    OR_SIGN("或签"),
    SEQUENTIAL("依次审批"),
    ;

    /** 中文含义 */
    private final String desc;

    /** 是否多实例策略（非 SINGLE 且非空） */
    public boolean isMultiInstance() {
        return this != SINGLE;
    }
}
