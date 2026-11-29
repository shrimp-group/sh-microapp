package com.wkclz.micro.wxapp.bean.req.validation;

import com.wkclz.micro.wxapp.bean.req.WxMaLoginReq;
import com.wkclz.micro.wxapp.bean.req.WxMaUserInfoUpdateReq;
import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 微信小程序请求校验器单元测试（不依赖 Spring 上下文）
 */
class WxMaValidatorsTest {

    @Test
    void loginFieldsShouldPassWhenReqIsNull() {
        assertTrue(new WxMaLoginFieldsValidator().isValid(null, null));
    }

    @Test
    void loginFieldsShouldPassWhenAllFieldsBlank() {
        assertTrue(new WxMaLoginFieldsValidator().isValid(new WxMaLoginReq(), mockContext()));
    }

    @Test
    void loginFieldsShouldPassWhenAllFieldsProvided() {
        WxMaLoginReq req = new WxMaLoginReq();
        req.setEncryptedData("e");
        req.setIv("i");
        req.setRawData("r");
        req.setSignature("s");
        assertTrue(new WxMaLoginFieldsValidator().isValid(req, mockContext()));
    }

    @Test
    void loginFieldsShouldRejectPartialFields() {
        WxMaLoginReq onlyEncryptedData = new WxMaLoginReq();
        onlyEncryptedData.setEncryptedData("e");
        assertFalse(new WxMaLoginFieldsValidator().isValid(onlyEncryptedData, mockContext()));

        WxMaLoginReq missingIv = new WxMaLoginReq();
        missingIv.setEncryptedData("e");
        missingIv.setRawData("r");
        missingIv.setSignature("s");
        assertFalse(new WxMaLoginFieldsValidator().isValid(missingIv, mockContext()));
    }

    @Test
    void userInfoUpdateShouldPassWhenReqIsNull() {
        assertTrue(new WxMaUserInfoUpdateValidator().isValid(null, null));
    }

    @Test
    void userInfoUpdateShouldRejectWhenBothBlank() {
        assertFalse(new WxMaUserInfoUpdateValidator().isValid(new WxMaUserInfoUpdateReq(), mockContext()));
    }

    @Test
    void userInfoUpdateShouldPassWhenAnyFieldProvided() {
        WxMaUserInfoUpdateReq withNickname = new WxMaUserInfoUpdateReq();
        withNickname.setNickname("nick");
        assertTrue(new WxMaUserInfoUpdateValidator().isValid(withNickname, mockContext()));

        WxMaUserInfoUpdateReq withAvatar = new WxMaUserInfoUpdateReq();
        withAvatar.setAvatar("avatar");
        assertTrue(new WxMaUserInfoUpdateValidator().isValid(withAvatar, mockContext()));
    }

    private ConstraintValidatorContext mockContext() {
        return org.mockito.Mockito.mock(ConstraintValidatorContext.class);
    }

}
