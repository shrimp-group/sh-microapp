package com.wkclz.micro.flowable.bean.constant;

/**
 * micro-flowable 模块常量
 */
public final class FlowableConstants {

    private FlowableConstants() {
    }

    // ========== 业务编码前缀（redisIdGenerator 生成） ==========

    /** 申请单编码前缀 */
    public static final String APPLY_CODE_PREFIX = "apply_";

    /** 流程编码前缀 */
    public static final String PROCESS_CODE_PREFIX = "flow_";

    /** 流程分类编码前缀 */
    public static final String CATEGORY_CODE_PREFIX = "flow_cat_";

    // ========== 部署 ==========

    /** 部署分布式锁键前缀（设计级串行，防并发重复部署） */
    public static final String DEPLOY_LOCK_PREFIX = "micro:flowable:deploy:lock:";

    /** 部署分布式锁持有上限（秒） */
    public static final int DEPLOY_LOCK_SECONDS = 30;

    // ========== 节点条件 ==========

    /** 网关无出边条件标记（差量同步清除条件时以空串落库，updateByIdSelective 不写 null） */
    public static final String EMPTY_CONDITION_EXPR = "";

    // ========== 审批人 ==========

    /** 空审批人占位符 */
    public static final String EMPTY_ASSIGNEE_PLACEHOLDER = "-";

    /** 审批人类型：指定用户 */
    public static final String ASSIGNEE_TYPE_USER = "USER";

    /** 审批人类型：角色 */
    public static final String ASSIGNEE_TYPE_ROLE = "ROLE";

    /** 审批人类型：部门 */
    public static final String ASSIGNEE_TYPE_DEPT = "DEPT";

    /** 审批人类型：流程发起人 */
    public static final String ASSIGNEE_TYPE_STARTER = "STARTER";

    /** 审批人类型：直属上级（经 FlowableOrgSpi 动态解析） */
    public static final String ASSIGNEE_TYPE_LEADER = "LEADER";

    /** 审批人类型：连续多级主管（assigneeValue 存级数，经 FlowableOrgSpi 动态解析） */
    public static final String ASSIGNEE_TYPE_MULTI_LEADER = "MULTI_LEADER";

    // ========== 发起审批人变量（与 sh-flowable-server 部署改写表达式配对） ==========

    /** 单审批人变量名前缀（assignee_ + nodeKey） */
    public static final String ASSIGNEE_VAR_PREFIX = "assignee_";

    /** 多实例审批人集合变量名前缀（assignees_ + nodeKey） */
    public static final String ASSIGNEES_VAR_PREFIX = "assignees_";
}
