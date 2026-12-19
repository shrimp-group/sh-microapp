package com.wkclz.micro.flowable.bean.req;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
@Schema(description = "抄送已读标记请求")
public class CcReadReq implements Serializable {

    @Schema(description = "单条抄送记录 ID（与 ids 二选一）")
    private Long id;

    @Schema(description = "批量抄送记录 ID（与 id 二选一）")
    private List<Long> ids;
}
