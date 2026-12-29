package com.wkclz.micro.dbview.bean.req;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

@Data
public class SqlExecuteReq implements Serializable {
    @NotBlank(message = "数据源编码不能为空")
    private String dsCode;
    @NotBlank(message = "SQL不能为空")
    private String sql;
}
