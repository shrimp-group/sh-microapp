package com.wkclz.micro.wxapp.rest;

import cn.binarywang.wx.miniapp.api.WxMaService;
import com.wkclz.micro.wxapp.config.WxMaConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/**
 * 微信服务器验签接口单元测试（mock 配置与 SDK）
 */
@ExtendWith(MockitoExtension.class)
class WxAppRestTest {

    @Mock
    private WxMaConfiguration configuration;

    @InjectMocks
    private WxAppRest rest;

    @Test
    void authGetShouldThrowWhenAnyParamBlank() {
        assertThrows(IllegalArgumentException.class, () -> rest.authGet(null, "t", "n", "e"));
        assertThrows(IllegalArgumentException.class, () -> rest.authGet("sig", "", "n", "e"));
        assertThrows(IllegalArgumentException.class, () -> rest.authGet("sig", "t", null, "e"));
        assertThrows(IllegalArgumentException.class, () -> rest.authGet("sig", "t", "n", " "));
    }

    @Test
    void authGetShouldReturnEchostrWhenSignatureValid() {
        WxMaService wxService = org.mockito.Mockito.mock(WxMaService.class);
        when(configuration.getMaService()).thenReturn(wxService);
        when(wxService.checkSignature("t", "n", "sig")).thenReturn(true);

        assertEquals("echostr", rest.authGet("sig", "t", "n", "echostr"));
    }

    @Test
    void authGetShouldReturnIllegalWhenSignatureInvalid() {
        WxMaService wxService = org.mockito.Mockito.mock(WxMaService.class);
        when(configuration.getMaService()).thenReturn(wxService);
        when(wxService.checkSignature("t", "n", "sig")).thenReturn(false);

        assertEquals("非法请求", rest.authGet("sig", "t", "n", "echostr"));
    }

}
