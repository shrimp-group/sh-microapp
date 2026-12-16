package com.wkclz.micro.shorturl.helper;

import com.wkclz.micro.shorturl.bean.constant.ShorturlConstants;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 短码工具单元测试（纯 JUnit5，无 Spring 上下文）
 */
class ShortCodeHelperTest {

    @Test
    void charsetShouldBe32CharsWithoutConfusable() {
        assertEquals(32, ShorturlConstants.CHARSET.length());
        assertFalse(ShorturlConstants.CHARSET.contains("o"));
        assertFalse(ShorturlConstants.CHARSET.contains("l"));
        assertFalse(ShorturlConstants.CHARSET.contains("0"));
        assertFalse(ShorturlConstants.CHARSET.contains("1"));
    }

    @Test
    void randomCodeWithFixedSeedShouldReturnValid6LengthCode() {
        String code = ShortCodeHelper.randomCode(6, new Random(42));
        assertEquals(6, code.length());
        assertTrue(ShortCodeHelper.isValidFormat(code));
    }

    @Test
    void randomCodeWithSecureRandomShouldReturnValid8LengthCode() {
        String code = ShortCodeHelper.randomCode(8);
        assertEquals(8, code.length());
        assertTrue(ShortCodeHelper.isValidFormat(code));
    }

    @Test
    void normalizeShouldTrimAndLowercase() {
        assertEquals("abc123", ShortCodeHelper.normalize("  ABC123  "));
    }

    @Test
    void normalizeShouldReturnNullWhenNullOrBlank() {
        assertNull(ShortCodeHelper.normalize(null));
        assertNull(ShortCodeHelper.normalize("   "));
    }

    @Test
    void isValidFormatShouldAcceptValid6LengthCode() {
        assertTrue(ShortCodeHelper.isValidFormat("abcdef"));
    }

    @Test
    void isValidFormatShouldReject5LengthCode() {
        assertFalse(ShortCodeHelper.isValidFormat("abcde"));
    }

    @Test
    void isValidFormatShouldRejectOverCustomMaxLength() {
        assertFalse(ShortCodeHelper.isValidFormat("abcdefghijkmnpqrs"));
        assertTrue(ShortCodeHelper.isValidFormat("abcdefghijkmnpqr"));
    }

    @Test
    void isValidFormatShouldRejectConfusableChars() {
        assertFalse(ShortCodeHelper.isValidFormat("abcdefo"));
        assertFalse(ShortCodeHelper.isValidFormat("abcdefl"));
        assertFalse(ShortCodeHelper.isValidFormat("abcdef0"));
        assertFalse(ShortCodeHelper.isValidFormat("abcdef1"));
    }

    @Test
    void isValidFormatShouldRejectNullAndEmpty() {
        assertFalse(ShortCodeHelper.isValidFormat(null));
        assertFalse(ShortCodeHelper.isValidFormat(""));
    }

    @Test
    void privateConstructorShouldBeInvokable() throws Exception {
        var ctor = ShortCodeHelper.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        assertNotNull(ctor.newInstance());
    }

}
