package com.wkclz.micro.shorturl.helper;

import com.wkclz.micro.shorturl.bean.constant.ShorturlConstants;

import java.security.SecureRandom;
import java.util.Random;

/**
 * Description: 短码工具（规范化 / 格式校验 / 随机短码生成）
 * @author wangkaicun
 */
public final class ShortCodeHelper {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private ShortCodeHelper() {
    }

    /**
     * 规范化短码：去除首尾空白并转小写；null 或空白返回 null
     */
    public static String normalize(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        return code.trim().toLowerCase();
    }

    /**
     * 校验短码格式：长度 [MIN_CODE_LENGTH, MAX_CUSTOM_LENGTH] 且每个字符均在字符集内
     */
    public static boolean isValidFormat(String code) {
        if (code == null || code.isEmpty()) {
            return false;
        }
        if (code.length() < ShorturlConstants.MIN_CODE_LENGTH
            || code.length() > ShorturlConstants.MAX_CUSTOM_LENGTH) {
            return false;
        }
        for (int i = 0; i < code.length(); i++) {
            if (ShorturlConstants.CHARSET.indexOf(code.charAt(i)) < 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * 使用 SecureRandom 生成指定长度随机短码
     */
    public static String randomCode(int length) {
        return randomCode(length, SECURE_RANDOM);
    }

    /**
     * 使用指定随机源逐位从字符集生成随机短码
     */
    public static String randomCode(int length, Random random) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ShorturlConstants.CHARSET.charAt(random.nextInt(ShorturlConstants.CHARSET.length())));
        }
        return sb.toString();
    }

}
