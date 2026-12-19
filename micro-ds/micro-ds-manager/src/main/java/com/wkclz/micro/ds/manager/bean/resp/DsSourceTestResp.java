package com.wkclz.micro.ds.manager.bean.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * Description: 数据源测试连接响应
 * @author wangkaicun
 */
@Data
@Schema(description = "数据源测试连接响应")
public class DsSourceTestResp implements Serializable {

    @Schema(description = "是否连接成功")
    private Boolean success;

    @Schema(description = "结果说明（成功/失败原因）")
    private String message;

    @Schema(description = "耗时（毫秒）")
    private Long costMs;

}
