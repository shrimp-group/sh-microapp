package com.wkclz.micro.wxapp.helper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 微信小程序 appId 校验工具单元测试
 */
class CheckerTest {

    @Test
    void shouldInstantiateUtilityClass() {
        // 隐式构造器为独立覆盖行，需显式 new 一次
        Checker checker = new Checker();
        assertNotNull(checker);
    }

    @Test
    void shouldRejectNullOrBlankAppId() {
        assertFalse(Checker.isValidWxAppId(null));
        assertFalse(Checker.isValidWxAppId(""));
    }

    @Test
    void shouldAcceptValidAppId() {
        assertTrue(Checker.isValidWxAppId("wx1234567890abcdef"));
        assertTrue(Checker.isValidWxAppId("wxA234567890ABCDEF"));
    }

    @Test
    void shouldRejectInvalidAppId() {
        assertFalse(Checker.isValidWxAppId("ab1234567890abcdef"));
        assertFalse(Checker.isValidWxAppId("wx1234567890abcde"));
        assertFalse(Checker.isValidWxAppId("wx1234567890abcdefg"));
    }

}
