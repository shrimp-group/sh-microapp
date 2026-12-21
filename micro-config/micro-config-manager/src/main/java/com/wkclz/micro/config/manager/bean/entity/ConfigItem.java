package com.wkclz.micro.config.manager.bean.entity;

import com.wkclz.core.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 配置项实体（config_item 表），config_key 唯一（uk_config_key 含 deleted）
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ConfigItem extends BaseEntity {

    private String configKey;

    private String configValue;

    private String configType;

    private String description;

    /**
     * 是否可空 0-不可空 1-可空
     */
    private Integer nullable;

    /**
     * 验证正则，空则不校验
     */
    private String verifyRegex;

    /**
     * 验证函数（SpEL，#value 引用原值，返回 Boolean），空则不校验
     */
    private String verifyFun;

}
