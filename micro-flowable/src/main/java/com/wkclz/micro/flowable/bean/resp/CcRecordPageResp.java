package com.wkclz.micro.flowable.bean.resp;

import com.wkclz.web.bean.EntityResp;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "我的抄送分页响应")
public class CcRecordPageResp extends EntityResp {
    @Schema(description = "流程实例 ID")
    private String procInsId;
    @Schema(description = "关联申请单 ID")
    private Long applyId;
    @Schema(description = "流程名称")
    private String processName;
    @Schema(description = "申请内容摘要")
    private String businessSummary;
    @Schema(description = "发起人")
    private String startUserId;
    @Schema(description = "申请状态：RUNNING/APPROVED/REJECTED/TERMINATED/WITHDRAWN")
    private String applyStatus;
    @Schema(description = "抄送节点 key")
    private String nodeKey;
    @Schema(description = "抄送节点名称")
    private String nodeName;
    @Schema(description = "已读标记：0=未读/1=已读")
    private Integer readFlag;
    @Schema(description = "已读时间")
    private LocalDateTime readTime;
}
