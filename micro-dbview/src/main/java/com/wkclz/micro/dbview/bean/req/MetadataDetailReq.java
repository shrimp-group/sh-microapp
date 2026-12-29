package com.wkclz.micro.dbview.bean.req;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

@Data
public class MetadataDetailReq implements Serializable {
    @NotBlank(message = "数据源编码不能为空")
    private String dsCode;
    private String schemaName;
    @NotBlank(message = "表名不能为空")
    private String tableName;
}
