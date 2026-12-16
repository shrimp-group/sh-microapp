package com.wkclz.micro.shorturl.rest;

import com.wkclz.micro.shorturl.service.RedirectService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * 短链跳转 REST 层单元测试：mock Service，验证 302 跳转与 404 提示页响应
 */
@ExtendWith(MockitoExtension.class)
class RedirectRestTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private RedirectService redirectService;

    @InjectMocks
    private RedirectRest rest;

    @Test
    void redirectShouldReturn302WhenResolved() {
        when(redirectService.resolve("abc234", request)).thenReturn("https://example.com/a");

        ResponseEntity<String> result = rest.redirect("abc234", request);

        assertEquals(HttpStatus.FOUND, result.getStatusCode());
        assertEquals(URI.create("https://example.com/a"), result.getHeaders().getLocation());
    }

    @Test
    void redirectShouldReturn404WhenNotResolved() {
        when(redirectService.resolve("miss01", request)).thenReturn(null);

        ResponseEntity<String> result = rest.redirect("miss01", request);

        assertEquals(HttpStatus.NOT_FOUND, result.getStatusCode());
        assertTrue(result.getBody().contains("链接不存在或已失效"));
        assertTrue(result.getHeaders().getContentType().includes(MediaType.TEXT_HTML));
    }

    @Test
    void redirectShouldEncodeNonAsciiTarget() {
        // 中文目标地址：302 且 Location 已 URL 编码
        when(redirectService.resolve("cn2345", request)).thenReturn("https://example.com/秒杀");

        ResponseEntity<String> result = rest.redirect("cn2345", request);

        assertEquals(HttpStatus.FOUND, result.getStatusCode());
        assertEquals(URI.create("https://example.com/%E7%A7%92%E6%9D%80"), result.getHeaders().getLocation());
    }

    @Test
    void redirectShouldReturn404WhenTargetIllegal() {
        // 目标地址无法构造合法 URI：与未命中一致返回 404 提示页
        when(redirectService.resolve("bad123", request)).thenReturn("https://exa mple.com/path");

        ResponseEntity<String> result = rest.redirect("bad123", request);

        assertEquals(HttpStatus.NOT_FOUND, result.getStatusCode());
        assertTrue(result.getBody().contains("链接不存在或已失效"));
    }

}
