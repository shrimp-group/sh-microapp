package com.wkclz.micro.form.bean.resp;

import com.wkclz.micro.form.bean.entity.FormField;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Schema(description = "版本信息响应（info 携带字段集）")
public class VersionResp {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "表单编码")
    private String formCode;

    @Schema(description = "业务版本号")
    private Integer version;

    @Schema(description = "版本状态 DRAFT=草稿 PUBLISHED=已发布 ARCHIVED=已归档")
    private String versionStatus;

    @Schema(description = "发布时间")
    private LocalDateTime publishTime;

    @Schema(description = "发布人")
    private String publishBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "修改时间")
    private LocalDateTime updateTime;

    @Schema(description = "字段集（按 sort 排序，仅 info 返回）")
    private List<FormField> fields;
}
