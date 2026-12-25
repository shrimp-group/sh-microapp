package com.wkclz.micro.dag.bean.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** DAG 边类型：NORMAL 普通依赖边；CONDITION 条件分支边（whenExpr 非空） */
@Getter
@RequiredArgsConstructor
public enum EdgeType {

    NORMAL("NORMAL"),
    CONDITION("CONDITION"),
    ;

    /** 落库与前后端约定的编码 */
    private final String code;
}
