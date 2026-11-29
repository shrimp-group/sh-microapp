package com.wkclz.micro.wxapp.rest;

import cn.binarywang.wx.miniapp.bean.WxMaPhoneNumberInfo;
import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.iam.session.bean.resp.LoginResp;
import com.wkclz.micro.wxapp.bean.entity.WxappUser;
import com.wkclz.micro.wxapp.bean.req.WxMaLoginReq;
import com.wkclz.micro.wxapp.bean.req.WxMaMobileBindReq;
import com.wkclz.micro.wxapp.bean.req.WxMaPhoneReq;
import com.wkclz.micro.wxapp.bean.req.WxappUserPageReq;
import com.wkclz.micro.wxapp.bean.req.WxMaUserInfoUpdateReq;
import com.wkclz.micro.wxapp.bean.resp.WxMaUserInfoResp;
import com.wkclz.micro.wxapp.bean.resp.WxappUserPageResp;
import com.wkclz.micro.wxapp.service.WxappUserService;
import com.wkclz.micro.wxapp.service.custom.WxMiniappService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 小程序用户 REST 单元测试（mockStatic 登录态 + mock Service）
 */
@ExtendWith(MockitoExtension.class)
class WxMaUserRestTest {

    @Mock
    private WxMiniappService wxMiniappService;

    @Mock
    private WxappUserService wxappUserService;

    @InjectMocks
    private WxMaUserRest rest;

    @Test
    void loginShouldDelegateToMiniappService() {
        LoginResp loginResp = new LoginResp();
        loginResp.setToken("token-1");
        when(wxMiniappService.miniappLogin(any(WxMaLoginReq.class), any(HttpServletRequest.class)))
            .thenReturn(loginResp);

        WxMaLoginReq req = new WxMaLoginReq();
        R<LoginResp> result = rest.customerMiniappLogin(req, org.mockito.Mockito.mock(HttpServletRequest.class));

        assertEquals("token-1", result.getData().getToken());
        verify(wxMiniappService).miniappLogin(any(WxMaLoginReq.class), any(HttpServletRequest.class));
    }

    @Test
    void userinfoShouldDelegateToMiniappService() {
        WxMaUserInfoResp resp = new WxMaUserInfoResp();
        resp.setUserCode("U001");
        when(wxMiniappService.miniappUserInfoResp()).thenReturn(resp);

        R<WxMaUserInfoResp> result = rest.customerMiniappUserinfo();

        assertEquals("U001", result.getData().getUserCode());
    }

    @Test
    void userinfoUpdateShouldConvertReqToEntity() {
        when(wxMiniappService.miniappUserinfoUpdate(any(WxappUser.class))).thenReturn(true);

        WxMaUserInfoUpdateReq req = new WxMaUserInfoUpdateReq();
        req.setNickname("nick");
        req.setAvatar("avatar");
        R<Boolean> result = rest.customerMiniappUserinfoUpdate(req);

        assertTrue(result.getData());
        ArgumentCaptor<WxappUser> captor = ArgumentCaptor.forClass(WxappUser.class);
        verify(wxMiniappService).miniappUserinfoUpdate(captor.capture());
        assertEquals("nick", captor.getValue().getNickname());
        assertEquals("avatar", captor.getValue().getAvatar());
    }

    @Test
    void mobileBindShouldDelegateToMiniappService() {
        WxMaMobileBindReq req = new WxMaMobileBindReq();

        R<Void> result = rest.miniappMobileBind(req);

        verify(wxMiniappService).miniappMobileBind(req);
        assertNull(result.getData());
    }

    @Test
    void phoneShouldDelegateToMiniappService() {
        WxMaPhoneNumberInfo phoneInfo = new WxMaPhoneNumberInfo();
        phoneInfo.setPhoneNumber("13800138000");
        when(wxMiniappService.getPhoneNoInfo(any(WxMaPhoneReq.class))).thenReturn(phoneInfo);

        WxMaPhoneReq req = new WxMaPhoneReq();
        R<WxMaPhoneNumberInfo> result = rest.phone(req);

        assertEquals("13800138000", result.getData().getPhoneNumber());
    }

    @Test
    void userPageShouldForceTenantAndConvertRecords() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getTenantCode).thenReturn("T1");
            WxappUser user = new WxappUser();
            user.setUserCode("U001");
            when(wxappUserService.getUserPage(any(WxappUser.class)))
                .thenReturn(PageData.of(List.of(user), 1L, 1L, 10L));

            R<PageData<WxappUserPageResp>> result = rest.wxappUserPage(new WxappUserPageReq());

            assertEquals(1, result.getData().getRecords().size());
            assertEquals("U001", result.getData().getRecords().get(0).getUserCode());
            ArgumentCaptor<WxappUser> captor = ArgumentCaptor.forClass(WxappUser.class);
            verify(wxappUserService).getUserPage(captor.capture());
            assertEquals("T1", captor.getValue().getTenantCode());
        }
    }

}
