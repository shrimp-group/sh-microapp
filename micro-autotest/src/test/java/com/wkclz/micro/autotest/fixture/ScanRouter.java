package com.wkclz.micro.autotest.fixture;

import com.wkclz.core.annotation.Router;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 扫描 fixture：@Router 描述覆盖（命中/未命中/无 @Schema/null 常量四种字段）
 */
@Router(module = "micro-autotest", prefix = "/scan")
public interface ScanRouter {

    @Schema(description = "scan get desc")
    String SCAN_GET = "/get";

    @Schema(description = "no match desc")
    String SCAN_NO_MATCH = "/none";

    String NO_SCHEMA_FIELD = "/noSchema";

    String NULL_FIELD = null;
}
