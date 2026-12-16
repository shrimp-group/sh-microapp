package com.wkclz.micro.shorturl.bean.enums;

/**
 * Description: 短链状态枚举
 * @author wangkaicun
 */
public enum SuLinkStatusEnum {

    ENABLED(1, "启用"),
    DISABLED(0, "停用");

    private final Integer code;
    private final String desc;

    SuLinkStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public Integer getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static SuLinkStatusEnum of(Integer code) {
        if (code == null) {
            return null;
        }
        for (SuLinkStatusEnum status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        return null;
    }

}
