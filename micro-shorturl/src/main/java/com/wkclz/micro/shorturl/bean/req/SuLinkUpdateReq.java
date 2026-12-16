package com.wkclz.micro.shorturl.bean.req;

import com.wkclz.web.bean.UpdateReq;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 短链修改请求
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "短链修改请求")
public class SuLinkUpdateReq extends UpdateReq {

    @NotBlank(message = "目标地址不能为空")
    @Schema(description = "目标地址", requiredMode = Schema.RequiredMode.REQUIRED)
    private String targetUrl;

    @Schema(description = "备注")
    private String remark;

}
