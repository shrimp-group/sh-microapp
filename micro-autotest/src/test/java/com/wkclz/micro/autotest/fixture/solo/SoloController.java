package com.wkclz.micro.autotest.fixture.solo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 扫描 fixture：独立子包（无 @Router，覆盖 appendDesc 空路由列表早退分支）
 */
@RestController
@RequestMapping("/solo")
public class SoloController {

    @GetMapping("/only")
    public String only() {
        return "only";
    }
}
