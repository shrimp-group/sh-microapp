package com.wkclz.micro.ds.client.bean.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * Description: 连接参数（key-value），持久化为 JSON 数组存于 ds_source.connect_params
 * @author wangkaicun
 */
@Data
@Schema(description = "连接参数")
public class DsParam {

    @Schema(description = "参数名")
    private String key;

    @Schema(description = "参数值")
    private String value;

    public DsParam() {
    }

    public DsParam(String key, String value) {
        this.key = key;
        this.value = value;
    }

    public static DsParam copy(DsParam source, DsParam target) {
        if (target == null) { target = new DsParam(); }
        if (source == null) { return target; }
        target.setKey(source.getKey());
        target.setValue(source.getValue());
        return target;
    }

}
