package com.wkclz.micro.dbview.bean.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DdlExecuteRequest {

    @NotBlank
    private String dsCode;

    private String schemaName;

    @NotBlank
    private String ddl;

    private Boolean confirmDangerous = false;
}
