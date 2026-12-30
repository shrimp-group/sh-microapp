package com.wkclz.micro.form.bean.entity;

import com.wkclz.core.base.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 表单版本表（form_version）。业务版本号字段为 formVersion（列 form_version），
 * 标准列块的 version 保留为框架乐观锁，与微 dag 的 dag_version 同例
 */

@Data
@EqualsAndHashCode(callSuper = false)
public class FormVersion extends BaseEntity {

    /**
     * 表单编码
     */
    @Schema(description = "表单编码")
    private String formCode;

    /**
     * 业务版本号
     */
    @Schema(description = "业务版本号")
    private Integer formVersion;

    /**
     * 版本状态 DRAFT/PUBLISHED/ARCHIVED
     */
    @Schema(description = "版本状态 DRAFT=草稿 PUBLISHED=已发布 ARCHIVED=已归档")
    private String versionStatus;

    /**
     * 发布时间
     */
    @Schema(description = "发布时间")
    private LocalDateTime publishTime;

    /**
     * 发布人
     */
    @Schema(description = "发布人")
    private String publishBy;

}
