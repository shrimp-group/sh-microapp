package com.wkclz.micro.shorturl.api;

import com.wkclz.micro.shorturl.bean.req.ShortUrlCreateReq;
import com.wkclz.micro.shorturl.bean.resp.ShortUrlCreateResp;
import com.wkclz.micro.shorturl.service.SuLinkService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 短链生成 API 单元测试：mock Service，验证委托转发与返回
 */
@ExtendWith(MockitoExtension.class)
class ShortUrlApiTest {

    @Mock
    private SuLinkService suLinkService;

    @InjectMocks
    private ShortUrlApi api;

    @Test
    void createShouldDelegateToService() {
        ShortUrlCreateReq req = new ShortUrlCreateReq();
        req.setTargetUrl("https://example.com/a");
        req.setBizType("promo");
        ShortUrlCreateResp expected = new ShortUrlCreateResp();
        expected.setShortCode("abc234");
        expected.setShortUrl("https://s.example.com/d/abc234");
        when(suLinkService.create(req)).thenReturn(expected);

        ShortUrlCreateResp result = api.create(req);

        assertSame(expected, result);
        assertEquals("abc234", result.getShortCode());
        assertEquals("https://s.example.com/d/abc234", result.getShortUrl());
        verify(suLinkService).create(req);
    }

}
