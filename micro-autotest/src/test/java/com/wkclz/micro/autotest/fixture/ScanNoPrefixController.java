package com.wkclz.micro.autotest.fixture;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 扫描 fixture：无类级 @RequestMapping（前缀为 null 分支）
 */
@RestController
public class ScanNoPrefixController {

    @GetMapping("/plain")
    public String plain() {
        return "plain";
    }
}
