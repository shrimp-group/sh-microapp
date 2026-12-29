package com.wkclz.micro.dbview.bean.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SqlExecuteRequest {

    @NotBlank
    private String dsCode;

    @NotBlank
    private String sql;

    private Integer maxRows = 1000;

    private Boolean confirmDangerous = false;
}
