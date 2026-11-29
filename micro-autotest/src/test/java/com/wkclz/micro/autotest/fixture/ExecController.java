package com.wkclz.micro.autotest.fixture;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 测试执行 fixture：覆盖 TestExecutor 全部请求构造分支（各 HTTP 方法、RequestBody/PathVariable/
 * RequestParam、GET 对象展开、POST 裸对象 JSON 兜底、4xx/5xx/异常）
 */
@RestController
@RequestMapping("/exec")
public class ExecController {

    @GetMapping("/get")
    public String get() {
        return "get";
    }

    @PostMapping("/post")
    public String post(@RequestBody GenFixtures.Body body) {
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

    @GetMapping("/fail")
    public ResponseEntity<String> fail() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @GetMapping("/error")
    public ResponseEntity<String> error() {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    }

    @GetMapping("/reqParam")
    public String reqParam(@RequestParam String q) {
        return "reqParam";
    }

    @GetMapping("/reqParamNullable")
    public String reqParamNullable(@RequestParam GenFixtures.Iface iface) {
        return "reqParamNullable";
    }

    @PostMapping("/pathVar/{id}")
    public String pathVar(@PathVariable String id) {
        return "pathVar";
    }

    @GetMapping("/getBean")
    public String getBean(ExecGetBean bean) {
        return "getBean";
    }

    @PostMapping("/postBean")
    public String postBean(ExecGetBean bean) {
        return "postBean";
    }

    @GetMapping("/boom")
    public String boom() {
        throw new IllegalStateException("boom");
    }
}
