package com.wkclz.micro.config.manager.bean.entity;

import com.wkclz.core.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 配置变更历史实体（config_history 表），manager 变更落库时同事务写入
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ConfigHistory extends BaseEntity {

    private String configKey;

    /**
     * 旧值（新增时为 NULL）
     */
    private String oldValue;

    /**
     * 新值（删除时为 NULL）
     */
    private String newValue;

    /**
     * 动作 CREATE/UPDATE/DELETE
     */
    private String action;

}
