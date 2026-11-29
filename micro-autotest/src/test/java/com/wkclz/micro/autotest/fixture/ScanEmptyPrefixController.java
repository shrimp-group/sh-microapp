package com.wkclz.micro.autotest.fixture;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 扫描 fixture：类级 @RequestMapping 无 value（前缀取 null 分支）
 */
@RestController
@RequestMapping
public class ScanEmptyPrefixController {

    @GetMapping("/z")
    public String z() {
        return "z";
    }
}
