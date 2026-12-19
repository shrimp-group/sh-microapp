package com.wkclz.micro.ds.manager.bean.resp;

import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.tool.utils.BeanUtil;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Description: 数据源分页响应（附带 pooled：当前实例是否已建池）
 * @author wangkaicun
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "数据源分页响应")
public class DsSourcePageResp extends DsSourceResp {

    @Schema(description = "当前实例是否已建池")
    private Boolean pooled;

    public static DsSourcePageResp copy(DsSource source) {
        return BeanUtil.cp(source, DsSourcePageResp.class);
    }

}
