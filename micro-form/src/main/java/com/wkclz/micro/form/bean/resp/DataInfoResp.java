package com.wkclz.micro.form.bean.resp;

import com.wkclz.micro.form.bean.entity.FormField;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Schema(description = "数据实例响应（info 携带该版本字段元数据，供前端按 label 渲染）")
public class DataInfoResp {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "表单编码")
    private String formCode;

    @Schema(description = "业务版本号")
    private Integer version;

    @Schema(description = "表单数据 JSON")
    private String dataJson;

    @Schema(description = "提交人")
    private String createBy;

    @Schema(description = "提交时间")
    private LocalDateTime createTime;

    @Schema(description = "该版本字段元数据（按 sort 排序，仅 info 返回）")
    private List<FormField> fields;
}
