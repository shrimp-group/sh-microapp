package com.wkclz.micro.autotest.fixture;

import com.wkclz.core.annotation.Router;

/**
 * 扫描 fixture：包级私有静态字段触发字段反射 IllegalAccessException 兜底分支
 */
@Router(module = "hidden", prefix = "/hidden")
public class ScanHiddenRouter {

    static String hiddenField = "/hidden";
}
