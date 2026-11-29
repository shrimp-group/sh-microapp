package com.wkclz.micro.autotest.fixture;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/**
 * 扫描 fixture：覆盖各映射注解解析、默认 GET、无斜杠 URI 补全、方法级 @Schema、无映射方法等分支
 */
@RestController
@RequestMapping("/scan")
public class ScanController {

    @GetMapping("/get")
    public String get() {
        return "get";
    }

    @PostMapping("/post")
    public String post() {
        return "post";
    }

    @PutMapping("/put")
    public String put() {
        return "put";
    }

    @DeleteMapping("/delete")
    public String delete() {
        return "delete";
    }

    @RequestMapping(value = "/reqMethod", method = RequestMethod.POST)
    public String reqMethod() {
        return "reqMethod";
    }

    @RequestMapping("/reqDefault")
    public String reqDefault() {
        return "reqDefault";
    }

    @GetMapping("noSlash")
    public String noSlash() {
        return "noSlash";
    }

    @Schema(description = "schema desc")
    @GetMapping("/withSchema")
    public String withSchema() {
        return "withSchema";
    }

    public String noMapping() {
        return "noMapping";
    }

    @GetMapping
    public String emptyValue() {
        return "emptyValue";
    }
}
