package com.wkclz.micro.wxapp.service.custom;

import cn.binarywang.wx.miniapp.api.WxMaService;
import cn.binarywang.wx.miniapp.api.WxMaUserService;
import cn.binarywang.wx.miniapp.bean.WxMaJscode2SessionResult;
import cn.binarywang.wx.miniapp.bean.WxMaPhoneNumberInfo;
import cn.binarywang.wx.miniapp.bean.WxMaUserInfo;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.iam.session.bean.resp.LoginResp;
import com.wkclz.micro.fileos.api.FileosSignApi;
import com.wkclz.micro.wxapp.bean.entity.WxappLoginLog;
import com.wkclz.micro.wxapp.bean.entity.WxappUser;
import com.wkclz.micro.wxapp.bean.req.WxMaLoginReq;
import com.wkclz.micro.wxapp.bean.req.WxMaMobileBindReq;
import com.wkclz.micro.wxapp.bean.req.WxMaPhoneReq;
import com.wkclz.micro.wxapp.bean.resp.WxMaUserInfoResp;
import com.wkclz.micro.wxapp.config.WxMaConfiguration;
import com.wkclz.micro.wxapp.mapper.WxappLoginLogMapper;
import com.wkclz.micro.wxapp.mapper.WxappUserMapper;
import com.wkclz.micro.wxapp.service.WxappUserService;
import com.wkclz.redis.helper.RedisIdGenerator;
import com.wkclz.web.helper.IpHelper;
import jakarta.servlet.http.HttpServletRequest;
import me.chanjar.weixin.common.error.WxErrorException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 小程序核心业务单元测试（微信 SDK 一律 mock，不发起真实微信调用）
 * 覆盖：登录新/老用户、用户信息校验、并发重复插入、信息更新、手机号绑定与解密
 */
@ExtendWith(MockitoExtension.class)
class WxMiniappServiceTest {

    private static final String APP_ID = "wx0123456789abcdef01";

    @Mock
    private FileosSignApi fileosSignApi;
    @Mock
    private WxMaConfiguration configuration;
    @Mock
    private WxappUserMapper wxappUserMapper;
    @Mock
    private WxappUserService wxappUserService;
    @Mock
    private WxappLoginLogMapper wxappLoginLogMapper;
    @Mock
    private RedisIdGenerator redisIdGenerator;
    @Mock
    private WxappLoginService wxappLoginService;

    @InjectMocks
    private WxMiniappService service;

    // ---------- 测试数据构造 ----------

    private WxMaLoginReq loginReq(boolean withUserInfo) {
        WxMaLoginReq req = new WxMaLoginReq();
        req.setAppId(APP_ID);
        req.setCode("code");
        if (withUserInfo) {
            req.setEncryptedData("enc");
            req.setIv("iv");
            req.setRawData("raw");
            req.setSignature("sig");
        }
        return req;
    }

    private WxMaJscode2SessionResult session() {
        WxMaJscode2SessionResult session = new WxMaJscode2SessionResult();
        session.setOpenid("openid");
        session.setUnionid("unionid");
        session.setSessionKey("sk");
        return session;
    }

    private WxMaUserInfo wxUserInfo(String nickname, String avatar, String gender) {
        WxMaUserInfo info = new WxMaUserInfo();
        info.setNickName(nickname);
        info.setAvatarUrl(avatar);
        info.setGender(gender);
        return info;
    }

    private WxappUser user(String nickname, String avatar, Integer gender) {
        WxappUser user = new WxappUser();
        user.setUserCode("U001");
        user.setOpenId("openid");
        user.setNickname(nickname);
        user.setAvatar(avatar);
        user.setGender(gender);
        return user;
    }

    /**
     * mock 微信服务链：configuration.getMaService → wxService.getUserService
     */
    private WxMaUserService mockWxUserService(String appId, WxMaService wxService) {
        when(wxService.getUserService()).thenReturn(mock(WxMaUserService.class));
        return wxService.getUserService();
    }

    private LoginResp loginResp() {
        return new LoginResp();
    }

    // ---------- miniappLogin ----------

    @Test
    void loginShouldWrapSessionError() {
        WxMaService wxService = mock(WxMaService.class);
        WxMaUserService userService = mockWxUserService(APP_ID, wxService);
        when(configuration.getMaService(APP_ID)).thenReturn(wxService);
        try {
            when(userService.getSessionInfo("code")).thenThrow(new WxErrorException("boom"));
        } catch (WxErrorException e) {
            throw new IllegalStateException(e);
        }

        assertThrows(ValidationException.class,
            () -> service.miniappLogin(loginReq(false), mock(HttpServletRequest.class)));
    }

    @Test
    void loginShouldCreateNewUserWithoutUserInfo() {
        try (MockedStatic<IpHelper> ipHelper = mockStatic(IpHelper.class)) {
            ipHelper.when(() -> IpHelper.getOriginIp(any(HttpServletRequest.class))).thenReturn("1.2.3.4");
            WxMaService wxService = mock(WxMaService.class);
            WxMaUserService userService = mockWxUserService(APP_ID, wxService);
            when(configuration.getMaService(APP_ID)).thenReturn(wxService);
            stubSession(userService, session());
            when(wxappUserMapper.getWxappUserByOpenId("openid")).thenReturn(null);
            when(redisIdGenerator.generateIdWithPrefix("wxapp_")).thenReturn("wxapp_1");
            when(wxappUserMapper.insert(any(WxappUser.class))).thenReturn(1);
            when(wxappLoginLogMapper.insert(any(WxappLoginLog.class))).thenReturn(1);
            when(wxappLoginService.login(any(WxappUser.class))).thenReturn(loginResp());

            LoginResp resp = service.miniappLogin(loginReq(false), mock(HttpServletRequest.class));

            assertNotNull(resp);
            ArgumentCaptor<WxappUser> captor = ArgumentCaptor.forClass(WxappUser.class);
            verify(wxappUserMapper).insert(captor.capture());
            assertEquals("wxapp_1", captor.getValue().getUserCode());
            assertEquals("wxapp_1", captor.getValue().getNickname());
            assertEquals(0, captor.getValue().getLoginTimes());
            assertEquals("openid", captor.getValue().getOpenId());
        }
    }

    @Test
    void loginShouldRejectFailedUserInfoCheck() {
        WxMaService wxService = mock(WxMaService.class);
        WxMaUserService userService = mockWxUserService(APP_ID, wxService);
        when(configuration.getMaService(APP_ID)).thenReturn(wxService);
        stubSession(userService, session());
        when(userService.checkUserInfo("sk", "raw", "sig")).thenReturn(false);

        assertThrows(ValidationException.class,
            () -> service.miniappLogin(loginReq(true), mock(HttpServletRequest.class)));
    }

    @Test
    void loginShouldCreateNewUserWithWechatUserInfo() {
        try (MockedStatic<IpHelper> ipHelper = mockStatic(IpHelper.class)) {
            ipHelper.when(() -> IpHelper.getOriginIp(any(HttpServletRequest.class))).thenReturn("1.2.3.4");
            WxMaService wxService = mock(WxMaService.class);
            WxMaUserService userService = mockWxUserService(APP_ID, wxService);
            when(configuration.getMaService(APP_ID)).thenReturn(wxService);
            stubSession(userService, session());
            when(userService.checkUserInfo("sk", "raw", "sig")).thenReturn(true);
            when(userService.getUserInfo("sk", "enc", "iv")).thenReturn(wxUserInfo("nick", "url", "1"));
            when(wxappUserMapper.getWxappUserByOpenId("openid")).thenReturn(null);
            when(wxappUserMapper.insert(any(WxappUser.class))).thenReturn(1);
            when(wxappLoginLogMapper.insert(any(WxappLoginLog.class))).thenReturn(1);
            when(wxappLoginService.login(any(WxappUser.class))).thenReturn(loginResp());

            service.miniappLogin(loginReq(true), mock(HttpServletRequest.class));

            ArgumentCaptor<WxappUser> captor = ArgumentCaptor.forClass(WxappUser.class);
            verify(wxappUserMapper).insert(captor.capture());
            assertEquals("nick", captor.getValue().getUserCode());
            assertEquals("nick", captor.getValue().getNickname());
            assertEquals("url", captor.getValue().getAvatar());
            assertEquals(1, captor.getValue().getGender());
        }
    }

    @Test
    void loginShouldRecoverFromDuplicateInsert() {
        try (MockedStatic<IpHelper> ipHelper = mockStatic(IpHelper.class)) {
            ipHelper.when(() -> IpHelper.getOriginIp(any(HttpServletRequest.class))).thenReturn("1.2.3.4");
            WxMaService wxService = mock(WxMaService.class);
            WxMaUserService userService = mockWxUserService(APP_ID, wxService);
            when(configuration.getMaService(APP_ID)).thenReturn(wxService);
            stubSession(userService, session());
            WxappUser existing = user("nick", "url", 1);
            when(wxappUserMapper.getWxappUserByOpenId("openid")).thenReturn(null, existing);
            doThrow(new DuplicateKeyException("dup")).when(wxappUserMapper).insert(any(WxappUser.class));
            when(wxappLoginLogMapper.insert(any(WxappLoginLog.class))).thenReturn(1);
            when(wxappLoginService.login(any(WxappUser.class))).thenReturn(loginResp());

            LoginResp resp = service.miniappLogin(loginReq(false), mock(HttpServletRequest.class));

            assertNotNull(resp);
            verify(wxappLoginService).login(existing);
        }
    }

    @Test
    void loginShouldFailWhenDuplicateInsertAndUserLost() {
        try (MockedStatic<IpHelper> ipHelper = mockStatic(IpHelper.class)) {
            ipHelper.when(() -> IpHelper.getOriginIp(any(HttpServletRequest.class))).thenReturn("1.2.3.4");
            WxMaService wxService = mock(WxMaService.class);
            WxMaUserService userService = mockWxUserService(APP_ID, wxService);
            when(configuration.getMaService(APP_ID)).thenReturn(wxService);
            stubSession(userService, session());
            when(wxappUserMapper.getWxappUserByOpenId("openid")).thenReturn(null, (WxappUser) null);
            doThrow(new DuplicateKeyException("dup")).when(wxappUserMapper).insert(any(WxappUser.class));

            assertThrows(ValidationException.class,
                () -> service.miniappLogin(loginReq(false), mock(HttpServletRequest.class)));
        }
    }

    @Test
    void loginShouldUpdateExistingUserWhenWechatInfoChanged() {
        try (MockedStatic<IpHelper> ipHelper = mockStatic(IpHelper.class)) {
            ipHelper.when(() -> IpHelper.getOriginIp(any(HttpServletRequest.class))).thenReturn("1.2.3.4");
            WxMaService wxService = mock(WxMaService.class);
            WxMaUserService userService = mockWxUserService(APP_ID, wxService);
            when(configuration.getMaService(APP_ID)).thenReturn(wxService);
            stubSession(userService, session());
            when(userService.checkUserInfo("sk", "raw", "sig")).thenReturn(true);
            when(userService.getUserInfo("sk", "enc", "iv")).thenReturn(wxUserInfo("new", "newUrl", "2"));
            when(wxappUserMapper.getWxappUserByOpenId("openid")).thenReturn(user("old", "oldUrl", 0));
            when(wxappLoginLogMapper.insert(any(WxappLoginLog.class))).thenReturn(1);
            when(wxappLoginService.login(any(WxappUser.class))).thenReturn(loginResp());

            service.miniappLogin(loginReq(true), mock(HttpServletRequest.class));

            ArgumentCaptor<WxappUser> captor = ArgumentCaptor.forClass(WxappUser.class);
            verify(wxappUserMapper).updateByIdSelective(captor.capture());
            assertEquals("new", captor.getValue().getNickname());
            assertEquals("newUrl", captor.getValue().getAvatar());
            assertEquals(2, captor.getValue().getGender());
        }
    }

    @Test
    void loginShouldUpdateExistingUserWhenGenderNull() {
        try (MockedStatic<IpHelper> ipHelper = mockStatic(IpHelper.class)) {
            ipHelper.when(() -> IpHelper.getOriginIp(any(HttpServletRequest.class))).thenReturn("1.2.3.4");
            WxMaService wxService = mock(WxMaService.class);
            WxMaUserService userService = mockWxUserService(APP_ID, wxService);
            when(configuration.getMaService(APP_ID)).thenReturn(wxService);
            stubSession(userService, session());
            when(userService.checkUserInfo("sk", "raw", "sig")).thenReturn(true);
            when(userService.getUserInfo("sk", "enc", "iv")).thenReturn(wxUserInfo("nick", "url", "1"));
            when(wxappUserMapper.getWxappUserByOpenId("openid")).thenReturn(user("nick", "url", null));
            when(wxappLoginLogMapper.insert(any(WxappLoginLog.class))).thenReturn(1);
            when(wxappLoginService.login(any(WxappUser.class))).thenReturn(loginResp());

            service.miniappLogin(loginReq(true), mock(HttpServletRequest.class));

            ArgumentCaptor<WxappUser> captor = ArgumentCaptor.forClass(WxappUser.class);
            verify(wxappUserMapper).updateByIdSelective(captor.capture());
            assertEquals(1, captor.getValue().getGender());
        }
    }

    @Test
    void loginShouldSkipUpdateWhenWechatInfoUnchanged() {
        try (MockedStatic<IpHelper> ipHelper = mockStatic(IpHelper.class)) {
            ipHelper.when(() -> IpHelper.getOriginIp(any(HttpServletRequest.class))).thenReturn("1.2.3.4");
            WxMaService wxService = mock(WxMaService.class);
            WxMaUserService userService = mockWxUserService(APP_ID, wxService);
            when(configuration.getMaService(APP_ID)).thenReturn(wxService);
            stubSession(userService, session());
            when(userService.checkUserInfo("sk", "raw", "sig")).thenReturn(true);
            when(userService.getUserInfo("sk", "enc", "iv")).thenReturn(wxUserInfo("nick", "url", "0"));
            when(wxappUserMapper.getWxappUserByOpenId("openid")).thenReturn(user("nick", "url", 0));
            when(wxappLoginLogMapper.insert(any(WxappLoginLog.class))).thenReturn(1);
            when(wxappLoginService.login(any(WxappUser.class))).thenReturn(loginResp());

            service.miniappLogin(loginReq(true), mock(HttpServletRequest.class));

            verify(wxappUserMapper, never()).updateByIdSelective(any(WxappUser.class));
        }
    }

    @Test
    void loginShouldSkipUpdateWhenNoUserInfoProvided() {
        try (MockedStatic<IpHelper> ipHelper = mockStatic(IpHelper.class)) {
            ipHelper.when(() -> IpHelper.getOriginIp(any(HttpServletRequest.class))).thenReturn("1.2.3.4");
            WxMaService wxService = mock(WxMaService.class);
            WxMaUserService userService = mockWxUserService(APP_ID, wxService);
            when(configuration.getMaService(APP_ID)).thenReturn(wxService);
            stubSession(userService, session());
            when(wxappUserMapper.getWxappUserByOpenId("openid")).thenReturn(user("nick", "url", 1));
            when(wxappLoginLogMapper.insert(any(WxappLoginLog.class))).thenReturn(1);
            when(wxappLoginService.login(any(WxappUser.class))).thenReturn(loginResp());

            service.miniappLogin(loginReq(false), mock(HttpServletRequest.class));

            verify(wxappUserMapper, never()).insert(any(WxappUser.class));
            verify(wxappUserMapper, never()).updateByIdSelective(any(WxappUser.class));
        }
    }

    // ---------- 用户信息查询与更新 ----------

    @Test
    void userInfoRespShouldMaskMobileAndSignAvatar() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getUserCode).thenReturn("U001");
            WxappUser dbUser = user("nick", "avatar", 1);
            dbUser.setMobile("13800138000");
            when(wxappUserMapper.getWxappUserByUserCode("U001")).thenReturn(dbUser);
            when(fileosSignApi.sign("avatar")).thenReturn("signed");

            WxMaUserInfoResp resp = service.miniappUserInfoResp();

            assertEquals("U001", resp.getUserCode());
            assertEquals("nick", resp.getNickname());
            assertEquals("signed", resp.getAvatar());
            assertEquals("openid", resp.getOpenId());
            assertEquals("138****8000", resp.getMobile());
        }
    }

    @Test
    void userInfoRespShouldKeepNullMobileUnmasked() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getUserCode).thenReturn("U001");
            WxappUser dbUser = user("nick", null, 1);
            when(wxappUserMapper.getWxappUserByUserCode("U001")).thenReturn(dbUser);

            WxMaUserInfoResp resp = service.miniappUserInfoResp();

            assertNull(resp.getMobile());
            assertNull(resp.getAvatar());
        }
    }

    @Test
    void userInfoShouldQueryByLoginUserCode() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getUserCode).thenReturn("U001");
            WxappUser dbUser = user("nick", "avatar", 1);
            when(wxappUserMapper.getWxappUserByUserCode("U001")).thenReturn(dbUser);

            assertSame(dbUser, service.miniappUserInfo());
        }
    }

    @Test
    void userinfoUpdateShouldThrowWhenUserMissing() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getUserCode).thenReturn("U001");
            when(wxappUserMapper.getWxappUserByUserCode("U001")).thenReturn(null);

            assertThrows(ValidationException.class,
                () -> service.miniappUserinfoUpdate(user("nick", "avatar", 1)));
        }
    }

    @Test
    void userinfoUpdateShouldApplyChangedFields() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getUserCode).thenReturn("U001");
            when(wxappUserMapper.getWxappUserByUserCode("U001")).thenReturn(user("old", "oldUrl", 1));
            when(wxappUserMapper.updateByIdSelective(any(WxappUser.class))).thenReturn(1);

            boolean updated = service.miniappUserinfoUpdate(user("new", "newUrl", 1));

            assertEquals(true, updated);
            ArgumentCaptor<WxappUser> captor = ArgumentCaptor.forClass(WxappUser.class);
            verify(wxappUserMapper).updateByIdSelective(captor.capture());
            assertEquals("new", captor.getValue().getNickname());
            assertEquals("newUrl", captor.getValue().getAvatar());
        }
    }

    @Test
    void userinfoUpdateShouldApplyBlankNicknameAsNull() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getUserCode).thenReturn("U001");
            when(wxappUserMapper.getWxappUserByUserCode("U001")).thenReturn(user("old", "oldUrl", 1));
            when(wxappUserMapper.updateByIdSelective(any(WxappUser.class))).thenReturn(1);

            WxappUser reqUser = user(null, "newUrl", 1);
            boolean updated = service.miniappUserinfoUpdate(reqUser);

            assertEquals(true, updated);
            ArgumentCaptor<WxappUser> captor = ArgumentCaptor.forClass(WxappUser.class);
            verify(wxappUserMapper).updateByIdSelective(captor.capture());
            assertNull(captor.getValue().getNickname());
            assertEquals("newUrl", captor.getValue().getAvatar());
        }
    }

    @Test
    void userinfoUpdateShouldSkipUpdateWhenUnchanged() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getUserCode).thenReturn("U001");
            when(wxappUserMapper.getWxappUserByUserCode("U001")).thenReturn(user("nick", "url", 1));

            boolean updated = service.miniappUserinfoUpdate(user("nick", "url", 1));

            assertEquals(true, updated);
            verify(wxappUserMapper, never()).updateByIdSelective(any(WxappUser.class));
        }
    }

    // ---------- 手机号绑定与解密 ----------

    @Test
    void mobileBindShouldWrapPhoneNumberError() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getUserCode).thenReturn("U001");
            WxMaService wxService = mock(WxMaService.class);
            WxMaUserService userService = mock(WxMaUserService.class);
            when(configuration.getMaService(APP_ID)).thenReturn(wxService);
            when(wxService.getUserService()).thenReturn(userService);
            try {
                when(userService.getPhoneNumber("code")).thenThrow(new WxErrorException("boom"));
            } catch (WxErrorException e) {
                throw new IllegalStateException(e);
            }

            WxMaMobileBindReq req = new WxMaMobileBindReq();
            req.setAppId(APP_ID);
            req.setCode("code");
            assertThrows(ValidationException.class, () -> service.miniappMobileBind(req));
        }
    }

    @Test
    void mobileBindShouldRejectInvalidMobile() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getUserCode).thenReturn("U001");
            WxMaService wxService = mock(WxMaService.class);
            WxMaUserService userService = mock(WxMaUserService.class);
            when(configuration.getMaService(APP_ID)).thenReturn(wxService);
            when(wxService.getUserService()).thenReturn(userService);
            stubPhoneNumber(userService, "123");

            WxMaMobileBindReq req = new WxMaMobileBindReq();
            req.setAppId(APP_ID);
            req.setCode("code");
            assertThrows(ValidationException.class, () -> service.miniappMobileBind(req));
        }
    }

    @Test
    void mobileBindShouldSaveValidMobile() {
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getUserCode).thenReturn("U001");
            WxMaService wxService = mock(WxMaService.class);
            WxMaUserService userService = mock(WxMaUserService.class);
            when(configuration.getMaService(APP_ID)).thenReturn(wxService);
            when(wxService.getUserService()).thenReturn(userService);
            stubPhoneNumber(userService, "13800138000");
            WxappUser dbUser = new WxappUser();
            dbUser.setUserCode("U001");
            when(wxappUserService.selectOneByEntity(any(WxappUser.class))).thenReturn(dbUser);
            when(wxappUserService.updateByIdSelective(any(WxappUser.class))).thenReturn(1);

            WxMaMobileBindReq req = new WxMaMobileBindReq();
            req.setAppId(APP_ID);
            req.setCode("code");
            service.miniappMobileBind(req);

            ArgumentCaptor<WxappUser> captor = ArgumentCaptor.forClass(WxappUser.class);
            verify(wxappUserService).updateByIdSelective(captor.capture());
            assertEquals("13800138000", captor.getValue().getMobile());
        }
    }

    @Test
    void getPhoneNoInfoShouldRejectFailedCheck() {
        WxMaService wxService = mock(WxMaService.class);
        WxMaUserService userService = mock(WxMaUserService.class);
        when(configuration.getMaService()).thenReturn(wxService);
        when(wxService.getUserService()).thenReturn(userService);
        when(userService.checkUserInfo("sk", "raw", "sig")).thenReturn(false);

        assertThrows(ValidationException.class, () -> service.getPhoneNoInfo(phoneReq()));
    }

    @Test
    void getPhoneNoInfoShouldReturnDecryptedPhone() {
        WxMaService wxService = mock(WxMaService.class);
        WxMaUserService userService = mock(WxMaUserService.class);
        when(configuration.getMaService()).thenReturn(wxService);
        when(wxService.getUserService()).thenReturn(userService);
        when(userService.checkUserInfo("sk", "raw", "sig")).thenReturn(true);
        WxMaPhoneNumberInfo phoneInfo = new WxMaPhoneNumberInfo();
        phoneInfo.setPhoneNumber("13800138000");
        when(userService.getPhoneNoInfo("sk", "enc", "iv")).thenReturn(phoneInfo);

        assertSame(phoneInfo, service.getPhoneNoInfo(phoneReq()));
    }

    // ---------- 辅助方法 ----------

    private void stubSession(WxMaUserService userService, WxMaJscode2SessionResult session) {
        try {
            when(userService.getSessionInfo("code")).thenReturn(session);
        } catch (WxErrorException e) {
            throw new IllegalStateException(e);
        }
    }

    private void stubPhoneNumber(WxMaUserService userService, String mobile) {
        try {
            WxMaPhoneNumberInfo info = new WxMaPhoneNumberInfo();
            info.setPhoneNumber(mobile);
            when(userService.getPhoneNumber("code")).thenReturn(info);
        } catch (WxErrorException e) {
            throw new IllegalStateException(e);
        }
    }

    private WxMaPhoneReq phoneReq() {
        WxMaPhoneReq req = new WxMaPhoneReq();
        req.setSessionKey("sk");
        req.setRawData("raw");
        req.setSignature("sig");
        req.setEncryptedData("enc");
        req.setIv("iv");
        return req;
    }

}
