package com.wkclz.micro.wxmp.service;

import com.wkclz.micro.wxmp.bean.entity.WxmpUser;
import com.wkclz.micro.wxmp.mapper.WxmpUserMapper;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 微信用户服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖：initUser 新用户/老用户全字段差异更新、userSubscribe 新用户/老用户、
 * userUnSbscribe 空参/未找到/已存在、getUserByUserCode 透传
 */
@ExtendWith(MockitoExtension.class)
class WxmpUserServiceTest {

    @Mock
    private WxmpUserMapper mapper;
    @Mock
    private RedisIdGenerator redisIdGenerator;

    private WxmpUserService service;

    @BeforeEach
    void setUp() {
        service = new WxmpUserService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "redisIdGenerator", redisIdGenerator);
    }

    @Test
    void initUserShouldInsertNewUserWhenOpenIdNotExisted() {
        WxmpUser user = new WxmpUser();
        user.setOpenId("openid-new");
        when(mapper.getWxmpUserByOpenId("openid-new")).thenReturn(null);
        when(redisIdGenerator.generateIdWithPrefix("wxmp_")).thenReturn("wxmp_001");
        when(mapper.insert(any(WxmpUser.class))).thenReturn(1);

        WxmpUser result = service.initUser(user);

        assertEquals("wxmp_001", result.getUserCode());
        assertEquals(1, result.getLoginTimes());
        verify(mapper).insert(user);
        verify(mapper, never()).updateByIdSelective(any());
    }

    @Test
    void initUserShouldUpdateDiffFieldsForExistingUser() {
        WxmpUser existed = new WxmpUser();
        existed.setOpenId("openid-old");
        existed.setUserCode("wxmp_000");
        existed.setLoginTimes(1);

        WxmpUser incoming = new WxmpUser();
        incoming.setOpenId("openid-old");
        incoming.setAppId("wx-app-2");
        incoming.setUnionId("union-2");
        incoming.setMobile("13800000000");
        incoming.setNickname("nick-2");
        incoming.setEmail("a2@b.c");
        incoming.setGender(2);
        incoming.setAvatar("http://avatar-2");
        incoming.setCountry("CN");
        incoming.setProvince("GD");
        incoming.setCity("SZ");
        incoming.setPrivilegeList("p1,p2");

        when(mapper.getWxmpUserByOpenId("openid-old")).thenReturn(existed);
        when(mapper.updateByIdSelective(any(WxmpUser.class))).thenReturn(1);

        WxmpUser result = service.initUser(incoming);

        assertSame(existed, result);
        assertEquals("wx-app-2", result.getAppId());
        assertEquals("union-2", result.getUnionId());
        assertEquals("13800000000", result.getMobile());
        assertEquals("nick-2", result.getNickname());
        assertEquals("a2@b.c", result.getEmail());
        assertEquals(2, result.getGender());
        assertEquals("http://avatar-2", result.getAvatar());
        assertEquals("CN", result.getCountry());
        assertEquals("GD", result.getProvince());
        assertEquals("SZ", result.getCity());
        assertEquals("p1,p2", result.getPrivilegeList());
        assertEquals(2, result.getLoginTimes());
        verify(mapper, never()).insert(any());
    }

    @Test
    void userSubscribeShouldInsertNewUserWithDefaultNickname() {
        WxmpUser user = new WxmpUser();
        user.setOpenId("openid-sub");
        when(mapper.getWxmpUserByOpenId("openid-sub")).thenReturn(null);
        when(redisIdGenerator.generateIdWithPrefix("wxmp_")).thenReturn("wxmp_100");
        when(mapper.insert(any(WxmpUser.class))).thenReturn(1);

        service.userSubscribe(user);

        assertEquals("wxmp_100", user.getUserCode());
        assertEquals(0, user.getLoginTimes());
        assertEquals(1, user.getSubscribeStatus());
        assertEquals("wxmp_100", user.getNickname());
        verify(mapper).insert(user);
    }

    @Test
    void userSubscribeShouldKeepNicknameWhenNotBlank() {
        WxmpUser user = new WxmpUser();
        user.setOpenId("openid-sub2");
        user.setNickname("nick");
        when(mapper.getWxmpUserByOpenId("openid-sub2")).thenReturn(null);
        when(redisIdGenerator.generateIdWithPrefix("wxmp_")).thenReturn("wxmp_101");
        when(mapper.insert(any(WxmpUser.class))).thenReturn(1);

        service.userSubscribe(user);

        assertEquals("nick", user.getNickname());
        verify(mapper).insert(user);
    }

    @Test
    void userSubscribeShouldUpdateSubscribeStatusForExistingUser() {
        WxmpUser existed = new WxmpUser();
        existed.setOpenId("openid-exist");
        existed.setSubscribeStatus(0);
        WxmpUser incoming = new WxmpUser();
        incoming.setOpenId("openid-exist");

        when(mapper.getWxmpUserByOpenId("openid-exist")).thenReturn(existed);
        when(mapper.updateByIdSelective(any(WxmpUser.class))).thenReturn(1);

        service.userSubscribe(incoming);

        ArgumentCaptor<WxmpUser> captor = ArgumentCaptor.forClass(WxmpUser.class);
        verify(mapper).updateByIdSelective(captor.capture());
        assertEquals(1, captor.getValue().getSubscribeStatus());
        verify(mapper, never()).insert(any());
    }

    @Test
    void userUnSbscribeShouldIgnoreBlankOpenId() {
        service.userUnSbscribe(" ");
        verify(mapper, never()).getWxmpUserByOpenId(any());
    }

    @Test
    void userUnSbscribeShouldUpdateWhenUserExisted() {
        WxmpUser existed = new WxmpUser();
        existed.setOpenId("openid-un");
        existed.setSubscribeStatus(1);
        when(mapper.getWxmpUserByOpenId("openid-un")).thenReturn(existed);
        when(mapper.updateByIdSelective(any(WxmpUser.class))).thenReturn(1);

        service.userUnSbscribe("openid-un");

        ArgumentCaptor<WxmpUser> captor = ArgumentCaptor.forClass(WxmpUser.class);
        verify(mapper).updateByIdSelective(captor.capture());
        assertEquals(0, captor.getValue().getSubscribeStatus());
    }

    @Test
    void userUnSbscribeShouldDoNothingWhenUserNotFound() {
        when(mapper.getWxmpUserByOpenId("openid-none")).thenReturn(null);
        service.userUnSbscribe("openid-none");
        verify(mapper, never()).updateByIdSelective(any());
    }

    @Test
    void getUserByUserCodeShouldDelegateToMapper() {
        WxmpUser user = new WxmpUser();
        user.setUserCode("U001");
        when(mapper.getWxmpUserByUserCode("U001")).thenReturn(user);

        WxmpUser result = service.getUserByUserCode("U001");

        assertSame(user, result);
        assertNull(service.getUserByUserCode("none"));
    }

}
