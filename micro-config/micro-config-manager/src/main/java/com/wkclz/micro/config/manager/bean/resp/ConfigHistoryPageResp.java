package com.wkclz.micro.config.manager.bean.resp;

import com.wkclz.micro.config.manager.bean.entity.ConfigHistory;
import com.wkclz.tool.utils.BeanUtil;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Description: 变更历史分页响应
 * @author wangkaicun
 */
@Data
@Schema(description = "变更历史分页响应")
public class ConfigHistoryPageResp implements Serializable {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "配置键")
    private String configKey;

    @Schema(description = "旧值（新增时为 NULL）")
    private String oldValue;

    @Schema(description = "新值（删除时为 NULL）")
    private String newValue;

    @Schema(description = "动作 CREATE/UPDATE/DELETE")
    private String action;

    @Schema(description = "操作人")
    private String createBy;

    @Schema(description = "操作时间")
    private LocalDateTime createTime;

    public static ConfigHistoryPageResp copy(ConfigHistory source) {
        return BeanUtil.cp(source, ConfigHistoryPageResp.class);
    }

}
