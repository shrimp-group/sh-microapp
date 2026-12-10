package com.wkclz.micro.flowable.bean.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 流程版本状态 */
@Getter
@RequiredArgsConstructor
public enum ProcessVersionStatus {

    DRAFT("草稿"),
    DEPLOYED("已部署"),
    DISABLED("已停用"),
    ;

    /** 中文含义 */
    private final String desc;
}
