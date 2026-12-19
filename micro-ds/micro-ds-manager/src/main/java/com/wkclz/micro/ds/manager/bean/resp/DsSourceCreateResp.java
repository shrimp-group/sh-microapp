package com.wkclz.micro.ds.manager.bean.resp;

import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.tool.utils.BeanUtil;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * Description: 数据源新增响应
 * @author wangkaicun
 */
@Data
@Schema(description = "数据源新增响应")
public class DsSourceCreateResp implements Serializable {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "数据源编码（留空新增时为自动生成结果）")
    private String dsCode;

    public static DsSourceCreateResp copy(DsSource source) {
        return BeanUtil.cp(source, DsSourceCreateResp.class);
    }

}
