package com.wkclz.micro.flowable.spi;

import com.wkclz.micro.flowable.bean.dto.ScriptAssigneeContext;

import java.util.List;

/**
 * 流程组织架构 SPI 接口
 * 角色成员、部门成员、审批人主管链等组织信息由业务系统提供：业务系统实现本接口并注册为 Spring Bean，
 * micro-flowable 发起申请时按节点配置（ROLE/DEPT/LEADER/MULTI_LEADER）调用解析；
 * 业务系统未实现本接口时，上述类型审批人解析将提示"暂不支持"
 */
public interface FlowableOrgSpi {

    /**
     * 按角色编码解析角色成员用户编码集合
     *
     * @param roleCode 角色编码（节点配置 assigneeValue）
     * @return 用户编码集合，可为空集合，禁止返回 null
     */
    List<String> getRoleUsers(String roleCode);

    /**
     * 按部门编码解析部门成员用户编码集合
     *
     * @param deptCode 部门编码（节点配置 assigneeValue）
     * @return 用户编码集合，可为空集合，禁止返回 null
     */
    List<String> getDeptUsers(String deptCode);

    /**
     * 解析指定用户的连续多级主管链
     *
     * @param userCode 用户编码
     * @param levels   主管级数（1=直属上级，n=连续 n 级主管，按由近到远顺序返回）
     * @return 主管用户编码集合，可为空集合，禁止返回 null
     */
    List<String> getLeaderChain(String userCode, int levels);

    /**
     * 返回流程管理员用户编码集合（空审批人策略 TO_ADMIN 转管理员时使用）
     *
     * @return 管理员用户编码集合，可为空集合，禁止返回 null
     */
    List<String> getAdminUsers();

    /**
     * 按脚本解析审批人：脚本标识/内容由节点配置 assigneeValue 传入，由业务系统定义脚本语法并执行，
     * 执行环境与安全约束由业务系统自行保证
     *
     * @param scriptValue 脚本标识或脚本内容（节点配置 assigneeValue）
     * @param context     解析上下文（流程编码/节点 key/发起人）
     * @return 审批人用户编码集合，可为空集合，禁止返回 null
     */
    List<String> resolveScriptUsers(String scriptValue, ScriptAssigneeContext context);
}
