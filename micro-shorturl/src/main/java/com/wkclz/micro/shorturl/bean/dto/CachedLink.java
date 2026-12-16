package com.wkclz.micro.shorturl.bean.dto;

import lombok.Data;

/**
 * Description: 短码缓存对象（targetUrl 为 null 表示负缓存，即短码不存在或已失效）
 * @author wangkaicun
 */
@Data
public class CachedLink {

    /**
     * 目标地址（为 null 表示负缓存）
     */
    private String targetUrl;

    /**
     * 业务分类
     */
    private String bizType;

    /**
     * 过期时间(epoch 毫秒)
     */
    private Long expireAtEpochMs;

    /**
     * 状态 1-启用 0-停用
     */
    private Integer status;

}
