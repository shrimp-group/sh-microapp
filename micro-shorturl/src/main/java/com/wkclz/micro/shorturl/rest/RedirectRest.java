package com.wkclz.micro.shorturl.rest;

import com.wkclz.micro.shorturl.bean.constant.ShorturlConstants;
import com.wkclz.micro.shorturl.service.RedirectService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

/**
 * Description: 短链公开跳转（免鉴权，路由不挂模块前缀，宿主应用 whiteList 需放行 /d/**）
 * @author wangkaicun
 */
@Slf4j
@RestController
public class RedirectRest {

    @Resource
    private RedirectService redirectService;

    @GetMapping(Route.REDIRECT_PREFIX + "/{shortCode}")
    public ResponseEntity<String> redirect(@PathVariable("shortCode") String shortCode, HttpServletRequest request) {
        String target = redirectService.resolve(shortCode, request);
        if (target == null) {
            return notFound();
        }
        URI location = buildLocation(target);
        if (location == null) {
            return notFound();
        }
        return ResponseEntity.status(HttpStatus.FOUND)
            .location(location)
            .build();
    }

    private ResponseEntity<String> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
            .body(ShorturlConstants.NOT_FOUND_HTML);
    }

    /**
     * 目标地址转跳转 Location（非 ASCII/非法字符编码；非法返回 null 走 404）
     */
    private URI buildLocation(String target) {
        try {
            return UriComponentsBuilder.fromUriString(target).encode().build().toUri();
        } catch (IllegalArgumentException e) {
            log.error("目标地址非法, target={}", target, e);
            return null;
        }
    }

}
