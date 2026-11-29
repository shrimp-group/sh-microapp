package com.wkclz.micro.autotest.fixture;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 扫描 fixture：类级前缀带尾部斜杠（去尾斜杠分支）
 */
@RestController
@RequestMapping("/trail/")
public class ScanTrailingSlashController {

    @GetMapping("/y")
    public String y() {
        return "y";
    }
}
