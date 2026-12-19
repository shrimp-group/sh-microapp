package com.wkclz.micro.ds.client.bean.enums;

/**
 * Description: 数据源状态枚举
 * @author wangkaicun
 */
public enum DsStatusEnum {

    ENABLE(1, "启用"),
    DISABLE(0, "停用");

    private final Integer code;
    private final String desc;

    DsStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public Integer getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

}
