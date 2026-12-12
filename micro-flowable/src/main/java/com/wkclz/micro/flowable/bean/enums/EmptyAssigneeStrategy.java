package com.wkclz.micro.flowable.bean.enums;

import lombok.Getter;

/**
 * 空审批人策略
 */
@Getter
public enum EmptyAssigneeStrategy {

    /** 跳过（默认）：审批人为空时注入空列表，由引擎跳过节点 */
    SKIP("跳过"),

    /** 转管理员：审批人为空时转交流程管理员（FlowableOrgSpi.getAdminUsers） */
    TO_ADMIN("转管理员"),

    /** 挂起：审批人为空时中断发起，提示人工处理 */
    SUSPEND("挂起");

    private final String desc;

    EmptyAssigneeStrategy(String desc) {
        this.desc = desc;
    }
}
