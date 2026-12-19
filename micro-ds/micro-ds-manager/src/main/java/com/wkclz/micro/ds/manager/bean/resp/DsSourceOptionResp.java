package com.wkclz.micro.ds.manager.bean.resp;

import com.wkclz.micro.ds.client.bean.dto.DsOptionDto;
import com.wkclz.tool.utils.BeanUtil;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * Description: 数据源选项响应（启用中）
 * @author wangkaicun
 */
@Data
@Schema(description = "数据源选项响应")
public class DsSourceOptionResp implements Serializable {

    @Schema(description = "数据源编码")
    private String dsCode;

    @Schema(description = "数据源名称")
    private String dsName;

    @Schema(description = "只读标记 1-只读 0-读写")
    private Integer readonly;

    public static DsSourceOptionResp copy(DsOptionDto source) {
        return BeanUtil.cp(source, DsSourceOptionResp.class);
    }

}
