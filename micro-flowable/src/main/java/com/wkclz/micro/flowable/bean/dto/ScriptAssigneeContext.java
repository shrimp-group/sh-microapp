package com.wkclz.micro.flowable.bean.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 脚本审批人解析上下文（FlowableOrgSpi.resolveScriptUsers 入参）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScriptAssigneeContext implements Serializable {

    /** 流程编码 */
    private String processCode;

    /** 节点 key */
    private String nodeKey;

    /** 发起人用户编码 */
    private String startUserId;
}
