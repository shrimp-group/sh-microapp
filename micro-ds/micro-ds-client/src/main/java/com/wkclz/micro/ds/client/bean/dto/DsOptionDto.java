package com.wkclz.micro.ds.client.bean.dto;

import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.tool.utils.BeanUtil;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * Description: 数据源选项（启用中），供业务侧选择数据源
 * @author wangkaicun
 */
@Data
@Schema(description = "数据源选项")
public class DsOptionDto {

    @Schema(description = "数据源编码")
    private String dsCode;

    @Schema(description = "数据源名称")
    private String dsName;

    @Schema(description = "只读标记 1-只读 0-读写")
    private Integer readonly;

    public static DsOptionDto copy(DsSource source) {
        return BeanUtil.cp(source, DsOptionDto.class);
    }

}
