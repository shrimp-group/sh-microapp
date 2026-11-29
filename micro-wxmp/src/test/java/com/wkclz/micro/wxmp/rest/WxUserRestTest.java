package com.wkclz.micro.wxmp.rest;

import com.wkclz.core.base.R;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.fileos.api.FileosSignApi;
import com.wkclz.micro.wxmp.bean.entity.WxmpUser;
import com.wkclz.micro.wxmp.bean.resp.WxUserResp;
import com.wkclz.micro.wxmp.service.WxmpUserService;
import com.wkclz.micro.wxmp.rest.cust.WxUserRest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * H5 用户 REST 单元测试（mockStatic 登录态 + mock 签名服务）
 * 覆盖：登录态取用户编码、用户查询与头像签名链接组装
 */
@ExtendWith(MockitoExtension.class)
class WxUserRestTest {

    @Mock
    private FileosSignApi fileosSignApi;
    @Mock
    private WxmpUserService wxmpUserService;

    @InjectMocks
    private WxUserRest rest;

    @Test
    void h5MineUserinfoShouldSignAvatar() {
        WxmpUser user = new WxmpUser();
        user.setUserCode("U001");
        user.setNickname("nick");
        user.setAvatar("http://raw-avatar");
        when(wxmpUserService.getUserByUserCode("U001")).thenReturn(user);
        when(fileosSignApi.sign("http://raw-avatar")).thenReturn("http://signed-avatar");

        R<WxUserResp> result;
        try (MockedStatic<IdentityContext> identity = mockStatic(IdentityContext.class)) {
            identity.when(IdentityContext::getUserCode).thenReturn("U001");
            result = rest.h5MineUserinfo();
        }

        assertEquals("U001", result.getData().getUserCode());
        assertEquals("nick", result.getData().getNickname());
        assertEquals("http://signed-avatar", result.getData().getAvatar());
    }

}
