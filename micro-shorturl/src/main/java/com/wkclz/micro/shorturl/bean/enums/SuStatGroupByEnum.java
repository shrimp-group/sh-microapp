package com.wkclz.micro.shorturl.bean.enums;

/**
 * Description: 统计聚合维度枚举
 * @author wangkaicun
 */
public enum SuStatGroupByEnum {

    CODE("code", "按短链"),
    BIZ_TYPE("bizType", "按业务分类");

    private final String value;
    private final String desc;

    SuStatGroupByEnum(String value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    public String getValue() {
        return value;
    }

    public String getDesc() {
        return desc;
    }

    public static SuStatGroupByEnum of(String value) {
        if (value == null) {
            return null;
        }
        for (SuStatGroupByEnum groupBy : values()) {
            if (groupBy.value.equals(value)) {
                return groupBy;
            }
        }
        return null;
    }

}
