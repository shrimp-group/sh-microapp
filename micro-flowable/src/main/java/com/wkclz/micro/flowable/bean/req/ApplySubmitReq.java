package com.wkclz.micro.flowable.bean.req;

import com.wkclz.web.bean.IdReq;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;
import java.util.Map;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "流程申请草稿提交请求")
public class ApplySubmitReq extends IdReq {
    @Schema(description = "自选审批人（nodeKey → 审批人用户编码列表，仅对 allowSelfSelect=1 的审批节点生效）")
    private Map<String, List<String>> nodeAssignees;
}
