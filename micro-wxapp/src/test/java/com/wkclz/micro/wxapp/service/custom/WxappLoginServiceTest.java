package com.wkclz.micro.wxapp.service.custom;

import com.wkclz.iam.session.bean.SessionCreateResult;
import com.wkclz.iam.session.bean.resp.LoginResp;
import com.wkclz.iam.session.enums.AuthType;
import com.wkclz.iam.session.enums.LoginStatus;
import com.wkclz.iam.session.service.SessionManager;
import com.wkclz.micro.wxapp.bean.entity.WxappUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 小程序登录会话服务单元测试（mock SessionManager）
 */
@ExtendWith(MockitoExtension.class)
class WxappLoginServiceTest {

    @Mock
    private SessionManager sessionManager;

    @InjectMocks
    private WxappLoginService service;

    private WxappUser user() {
        WxappUser user = new WxappUser();
        user.setUserCode("U001");
        user.setOpenId("openid");
        user.setNickname("nick");
        user.setAvatar("avatar");
        return user;
    }

    @Test
    void loginShouldCreateWechatMiniSessionAndBuildResp() {
        SessionCreateResult result = new SessionCreateResult();
        result.setToken("token-1");
        when(sessionManager.createSession(any(), any())).thenReturn(result);

        LoginResp resp = service.login(user());

        assertEquals("token-1", resp.getToken());
        assertEquals("U001", resp.getUserCode());
        assertEquals("openid", resp.getUsername());
        assertEquals("nick", resp.getNickname());
        assertEquals("avatar", resp.getAvatar());
        assertEquals(LoginStatus.SUCCESS.getCode(), resp.getLoginStatus());
        assertEquals(LoginStatus.SUCCESS.getMessage(), resp.getLoginMessage());

        ArgumentCaptor<com.wkclz.core.identity.UserIdentity> captor =
            ArgumentCaptor.forClass(com.wkclz.core.identity.UserIdentity.class);
        verify(sessionManager).createSession(captor.capture(), any(AuthType.class));
        assertEquals("U001", captor.getValue().getUserCode());
        assertEquals("openid", captor.getValue().getUsername());
    }

}
