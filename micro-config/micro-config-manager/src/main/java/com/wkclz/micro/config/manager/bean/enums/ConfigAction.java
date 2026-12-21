package com.wkclz.micro.config.manager.bean.enums;

import lombok.Getter;

/**
 * Description: 配置变更动作枚举（写入 config_history.action）
 * @author wangkaicun
 */
@Getter
public enum ConfigAction {

    CREATE("新增"),
    UPDATE("修改"),
    DELETE("删除");

    private final String desc;

    ConfigAction(String desc) {
        this.desc = desc;
    }

}
