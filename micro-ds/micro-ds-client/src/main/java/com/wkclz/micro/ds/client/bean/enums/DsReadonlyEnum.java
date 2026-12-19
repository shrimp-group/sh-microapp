package com.wkclz.micro.ds.client.bean.enums;

/**
 * Description: 数据源只读标记枚举（readonly 字段取值：1-只读 0-读写）
 * @author wangkaicun
 */
public enum DsReadonlyEnum {

    READ_WRITE(0, "读写"),
    READONLY(1, "只读");

    private final Integer code;
    private final String desc;

    DsReadonlyEnum(Integer code, String desc) {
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
