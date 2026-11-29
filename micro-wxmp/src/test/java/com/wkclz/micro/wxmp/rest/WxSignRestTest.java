package com.wkclz.micro.wxmp.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.wxmp.bean.req.WxSignReq;
import com.wkclz.micro.wxmp.config.WxMpConfiguration;
import com.wkclz.micro.wxmp.rest.mp.WxSignRest;
import me.chanjar.weixin.common.bean.WxJsapiSignature;
import me.chanjar.weixin.mp.api.WxMpService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * JSAPI 签名 REST 单元测试：参数转发与签名返回
 */
@ExtendWith(MockitoExtension.class)
class WxSignRestTest {

    @Mock
    private WxMpConfiguration wxMpConfiguration;
    @Mock
    private WxMpService mpService;

    @InjectMocks
    private WxSignRest rest;

    @Test
    void h5WxSignShouldCreateSignature() throws Exception {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        WxJsapiSignature signature = WxJsapiSignature.builder()
            .appId("wx-app-1").nonceStr("nonce").signature("sig").url("https://a.b/c").timestamp(1L).build();
        when(mpService.createJsapiSignature("https://a.b/c")).thenReturn(signature);

        WxSignReq req = new WxSignReq();
        req.setAppId("wx-app-1");
        req.setUrl("https://a.b/c");

        R<WxJsapiSignature> result = rest.h5WxSign(req);

        assertEquals("sig", result.getData().getSignature());
        verify(mpService).createJsapiSignature("https://a.b/c");
    }

}
