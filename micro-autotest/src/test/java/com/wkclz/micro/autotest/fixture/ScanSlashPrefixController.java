package com.wkclz.micro.autotest.fixture;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 扫描 fixture：类级前缀缺省起始斜杠（补 "/" 分支）
 */
@RestController
@RequestMapping("slash")
public class ScanSlashPrefixController {

    @GetMapping("/x")
    public String x() {
        return "x";
    }
}
