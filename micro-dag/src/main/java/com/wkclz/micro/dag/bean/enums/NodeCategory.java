package com.wkclz.micro.dag.bean.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** NodeHandler 分类保留值：SYSTEM 系统节点永久生效，DEMO 演示节点受 dag.demo-enabled 开关限制；业务节点使用自定义分类名（支持中文），空串归默认分类，仅用于设计器展示与筛选，不参与运行逻辑 */
@Getter
@RequiredArgsConstructor
public enum NodeCategory {

    SYSTEM("系统节点"),
    DEMO("演示节点"),
    ;

    /** 中文含义 */
    private final String desc;
}
