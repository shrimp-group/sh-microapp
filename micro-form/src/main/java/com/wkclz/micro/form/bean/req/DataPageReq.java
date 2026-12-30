package com.wkclz.micro.form.bean.req;

import com.wkclz.web.bean.PageReq;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "数据实例分页查询请求（formCode 必选，version/提交人/时间范围可选）")
public class DataPageReq extends PageReq {

    @NotBlank(message = "表单编码不能为空")
    @Schema(description = "表单编码")
    private String formCode;

    @Schema(description = "业务版本号【精确匹配】")
    private Integer version;

    @Schema(description = "提交人【精确匹配】")
    private String createBy;

    @Schema(description = "提交时间起过滤（含头，begin >=，前端负责格式转换）")
    private String createTimeBegin;

    @Schema(description = "提交时间止过滤（含尾，end <=，前端负责格式转换）")
    private String createTimeEnd;
}
