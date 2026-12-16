package com.wkclz.micro.shorturl.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table su_link (短链)
 */

@Data
@EqualsAndHashCode(callSuper = true)
public class SuLink extends BaseEntity {

    /**
     * 短码
     */
    @Schema(description = "短码")
    private String shortCode;

    /**
     * 目标地址
     */
    @Schema(description = "目标地址")
    private String targetUrl;

    /**
     * 业务分类(自由字符串,仅统计维度)
     */
    @Schema(description = "业务分类(自由字符串,仅统计维度)")
    private String bizType;

    /**
     * 过期时间
     */
    @Schema(description = "过期时间")
    private LocalDateTime expireTime;

    /**
     * 状态 1-启用 0-停用
     */
    @Schema(description = "状态 1-启用 0-停用")
    private Integer status;

    /**
     * 累计访问次数(PV)
     */
    @Schema(description = "累计访问次数(PV)")
    private Long visitCount;

    /**
     * 是否自定义短码 1-是 0-否
     */
    @Schema(description = "是否自定义短码 1-是 0-否")
    private Integer customFlag;


    public static SuLink copy(SuLink source, SuLink target) {
        if (target == null) { target = new SuLink(); }
        if (source == null) { return target; }
        target.setId(source.getId());
        target.setShortCode(source.getShortCode());
        target.setTargetUrl(source.getTargetUrl());
        target.setBizType(source.getBizType());
        target.setExpireTime(source.getExpireTime());
        target.setStatus(source.getStatus());
        target.setVisitCount(source.getVisitCount());
        target.setCustomFlag(source.getCustomFlag());
        target.setSort(source.getSort());
        target.setCreateTime(source.getCreateTime());
        target.setCreateBy(source.getCreateBy());
        target.setUpdateTime(source.getUpdateTime());
        target.setUpdateBy(source.getUpdateBy());
        target.setRemark(source.getRemark());
        target.setVersion(source.getVersion());
        return target;
    }

    public static SuLink copyIfNotNull(SuLink source, SuLink target) {
        if (target == null) { target = new SuLink(); }
        if (source == null) { return target; }
        if (source.getId() != null) { target.setId(source.getId()); }
        if (source.getShortCode() != null) { target.setShortCode(source.getShortCode()); }
        if (source.getTargetUrl() != null) { target.setTargetUrl(source.getTargetUrl()); }
        if (source.getBizType() != null) { target.setBizType(source.getBizType()); }
        if (source.getExpireTime() != null) { target.setExpireTime(source.getExpireTime()); }
        if (source.getStatus() != null) { target.setStatus(source.getStatus()); }
        if (source.getVisitCount() != null) { target.setVisitCount(source.getVisitCount()); }
        if (source.getCustomFlag() != null) { target.setCustomFlag(source.getCustomFlag()); }
        if (source.getSort() != null) { target.setSort(source.getSort()); }
        if (source.getCreateTime() != null) { target.setCreateTime(source.getCreateTime()); }
        if (source.getCreateBy() != null) { target.setCreateBy(source.getCreateBy()); }
        if (source.getUpdateTime() != null) { target.setUpdateTime(source.getUpdateTime()); }
        if (source.getUpdateBy() != null) { target.setUpdateBy(source.getUpdateBy()); }
        if (source.getRemark() != null) { target.setRemark(source.getRemark()); }
        if (source.getVersion() != null) { target.setVersion(source.getVersion()); }
        return target;
    }

}
