package com.wkclz.micro.flowable.bean.req;

import com.wkclz.web.bean.PageReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "我的抄送分页查询")
public class CcRecordPageReq extends PageReq {
    @Schema(description = "已读状态：0=未读/1=已读，空=全部")
    private Integer readFlag;
    @Schema(description = "关键字（流程名称/单据摘要模糊匹配）")
    private String keyword;
}
