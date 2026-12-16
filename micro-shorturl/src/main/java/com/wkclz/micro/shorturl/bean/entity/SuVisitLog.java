package com.wkclz.micro.shorturl.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description Create by shrimp-gen
 * @author wangkaicun
 * @table su_visit_log (短链访问明细)
 */

@Data
@EqualsAndHashCode(callSuper = true)
public class SuVisitLog extends BaseEntity {

    /**
     * 短码
     */
    @Schema(description = "短码")
    private String shortCode;

    /**
     * 业务分类(冗余,便于聚合)
     */
    @Schema(description = "业务分类(冗余,便于聚合)")
    private String bizType;

    /**
     * 访客IP
     */
    @Schema(description = "访客IP")
    private String ip;

    /**
     * User-Agent
     */
    @Schema(description = "User-Agent")
    private String userAgent;

    /**
     * 来源页
     */
    @Schema(description = "来源页")
    private String referer;


    public static SuVisitLog copy(SuVisitLog source, SuVisitLog target) {
        if (target == null) { target = new SuVisitLog(); }
        if (source == null) { return target; }
        target.setId(source.getId());
        target.setShortCode(source.getShortCode());
        target.setBizType(source.getBizType());
        target.setIp(source.getIp());
        target.setUserAgent(source.getUserAgent());
        target.setReferer(source.getReferer());
        target.setSort(source.getSort());
        target.setCreateTime(source.getCreateTime());
        target.setCreateBy(source.getCreateBy());
        target.setUpdateTime(source.getUpdateTime());
        target.setUpdateBy(source.getUpdateBy());
        target.setRemark(source.getRemark());
        target.setVersion(source.getVersion());
        return target;
    }

    public static SuVisitLog copyIfNotNull(SuVisitLog source, SuVisitLog target) {
        if (target == null) { target = new SuVisitLog(); }
        if (source == null) { return target; }
        if (source.getId() != null) { target.setId(source.getId()); }
        if (source.getShortCode() != null) { target.setShortCode(source.getShortCode()); }
        if (source.getBizType() != null) { target.setBizType(source.getBizType()); }
        if (source.getIp() != null) { target.setIp(source.getIp()); }
        if (source.getUserAgent() != null) { target.setUserAgent(source.getUserAgent()); }
        if (source.getReferer() != null) { target.setReferer(source.getReferer()); }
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
