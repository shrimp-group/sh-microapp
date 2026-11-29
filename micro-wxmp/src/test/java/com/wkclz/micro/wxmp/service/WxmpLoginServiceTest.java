package com.wkclz.micro.wxmp.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.iam.session.bean.SessionCreateResult;
import com.wkclz.iam.session.enums.AuthType;
import com.wkclz.iam.session.service.SessionManager;
import com.wkclz.micro.wxmp.bean.entity.WxmpLoginLog;
import com.wkclz.micro.wxmp.bean.entity.WxmpUser;
import com.wkclz.micro.wxmp.bean.resp.WxmpLoginResp;
import com.wkclz.micro.wxmp.config.WxMpConfiguration;
import jakarta.servlet.http.HttpServletRequest;
import me.chanjar.weixin.common.bean.WxOAuth2UserInfo;
import me.chanjar.weixin.common.bean.oauth2.WxOAuth2AccessToken;
import me.chanjar.weixin.common.error.WxError;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.common.service.WxOAuth2Service;
import me.chanjar.weixin.mp.api.WxMpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公众号 OAuth2 登录服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖：appid 无配置、微信接口调用失败、登录成功（含/不含 privileges）、
 * 会话创建、登录日志记录与响应组装
 */
@ExtendWith(MockitoExtension.class)
class WxmpLoginServiceTest {

    @Mock
    private SessionManager sessionManager;
    @Mock
    private WxmpUserService wxmpUserService;
    @Mock
    private WxMpConfiguration wxMpConfiguration;
    @Mock
    private WxmpLoginLogService wxmpLoginLogService;
    @Mock
    private WxMpService mpService;
    @Mock
    private WxOAuth2Service oAuth2Service;
    @Mock
    private HttpServletRequest request;

    private WxmpLoginService service;

    @BeforeEach
    void setUp() {
        service = new WxmpLoginService();
        ReflectionTestUtils.setField(service, "sessionManager", sessionManager);
        ReflectionTestUtils.setField(service, "wxmpUserService", wxmpUserService);
        ReflectionTestUtils.setField(service, "wxMpConfiguration", wxMpConfiguration);
        ReflectionTestUtils.setField(service, "wxmpLoginLogService", wxmpLoginLogService);
    }

    private WxOAuth2UserInfo wxUserInfo(String[] privileges) {
        WxOAuth2UserInfo info = new WxOAuth2UserInfo();
        info.setOpenid("openid-1");
        info.setUnionId("union-1");
        info.setNickname("nick");
        info.setSex(1);
        info.setHeadImgUrl("http://avatar");
        info.setCountry("CN");
        info.setProvince("GD");
        info.setCity("SZ");
        info.setPrivileges(privileges);
        return info;
    }

    private void stubLoginSuccess(String[] privileges) throws Exception {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        when(mpService.getOAuth2Service()).thenReturn(oAuth2Service);
        when(oAuth2Service.getAccessToken("code-1")).thenReturn(new WxOAuth2AccessToken());
        when(oAuth2Service.getUserInfo(any(WxOAuth2AccessToken.class), eq("zh_CN"))).thenReturn(wxUserInfo(privileges));
        WxmpUser user = new WxmpUser();
        user.setUserCode("U001");
        user.setOpenId("openid-1");
        user.setNickname("nick");
        user.setAvatar("http://avatar");
        when(wxmpUserService.initUser(any(WxmpUser.class))).thenReturn(user);
        SessionCreateResult createResult = new SessionCreateResult();
        createResult.setToken("jwt-token");
        when(sessionManager.createSession(any(), eq(AuthType.WECHAT_MP))).thenReturn(createResult);
        when(request.getHeader("x-forwarded-for")).thenReturn("1.2.3.4");
    }

    @Test
    void loginShouldThrowWhenAppIdNotConfigured() {
        when(wxMpConfiguration.getMpService("wx-none")).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.login("wx-none", "code-1", request));
    }

    @Test
    void loginShouldThrowWhenWechatApiFailed() throws Exception {
        when(wxMpConfiguration.getMpService("wx-app-1")).thenReturn(mpService);
        when(mpService.getOAuth2Service()).thenReturn(oAuth2Service);
        WxError error = WxError.builder().errorCode(40029).errorMsg("invalid code").build();
        when(oAuth2Service.getAccessToken("code-1")).thenThrow(new WxErrorException(error));

        assertThrows(ValidationException.class, () -> service.login("wx-app-1", "code-1", request));
    }

    @Test
    void loginShouldCreateSessionAndLogWhenSuccess() throws Exception {
        stubLoginSuccess(new String[]{"p1", "p2"});
        WxmpLoginResp resp = service.login("wx-app-1", "code-1", request);

        assertEquals("jwt-token", resp.getToken());
        assertEquals("U001", resp.getUserCode());
        assertEquals("openid-1", resp.getOpenId());
        assertEquals("nick", resp.getNickname());
        assertEquals("http://avatar", resp.getAvatar());

        ArgumentCaptor<WxmpUser> userCaptor = ArgumentCaptor.forClass(WxmpUser.class);
        verify(wxmpUserService).initUser(userCaptor.capture());
        assertEquals("wx-app-1", userCaptor.getValue().getAppId());
        assertEquals("p1,p2", userCaptor.getValue().getPrivilegeList());

        verify(wxmpLoginLogService).insert(any(WxmpLoginLog.class));
        verify(sessionManager).createSession(any(), eq(AuthType.WECHAT_MP));
    }

    @Test
    void loginShouldSkipPrivilegeJoinWhenPrivilegesEmpty() throws Exception {
        stubLoginSuccess(null);
        WxmpLoginResp resp = service.login("wx-app-1", "code-1", request);

        assertNotNull(resp);
        ArgumentCaptor<WxmpUser> userCaptor = ArgumentCaptor.forClass(WxmpUser.class);
        verify(wxmpUserService).initUser(userCaptor.capture());
        assertNull(userCaptor.getValue().getPrivilegeList());
    }

}
