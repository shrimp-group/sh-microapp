package com.wkclz.micro.wxmp.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.wxmp.bean.resp.WxmpLoginResp;
import com.wkclz.micro.wxmp.service.WxmpLoginService;
import com.wkclz.micro.wxmp.rest.cust.WxmpLoginRest;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公众号登录 REST 单元测试：参数转发与响应封装
 */
@ExtendWith(MockitoExtension.class)
class WxmpLoginRestTest {

    @Mock
    private WxmpLoginService wxmpLoginService;
    @Mock
    private HttpServletRequest request;

    @InjectMocks
    private WxmpLoginRest rest;

    @Test
    void publicWxmpLoginAppidShouldDelegateToService() {
        WxmpLoginResp loginResp = new WxmpLoginResp();
        loginResp.setToken("jwt-token");
        loginResp.setOpenId("openid-1");
        when(wxmpLoginService.login("wx-app-1", "code-1", request)).thenReturn(loginResp);

        R<WxmpLoginResp> result = rest.publicWxmpLoginAppid("wx-app-1", "code-1", request);

        assertEquals("jwt-token", result.getData().getToken());
        verify(wxmpLoginService).login("wx-app-1", "code-1", request);
    }

}
