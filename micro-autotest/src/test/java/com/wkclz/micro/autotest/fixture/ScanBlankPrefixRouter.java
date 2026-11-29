package com.wkclz.micro.autotest.fixture;

import com.wkclz.core.annotation.Router;

/**
 * 扫描 fixture：@Router 空前缀（prefix 置空串分支）
 */
@Router(module = "micro-autotest", prefix = "")
public interface ScanBlankPrefixRouter {

    String UNUSED_FIELD = "/unused";
}
