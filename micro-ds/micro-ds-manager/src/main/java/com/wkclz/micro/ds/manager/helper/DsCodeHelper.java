package com.wkclz.micro.ds.manager.helper;

import java.security.SecureRandom;
import java.util.Random;
import java.util.regex.Pattern;

/**
 * Description: 数据源编码工具（格式校验 / 随机码生成）
 * @author wangkaicun
 */
public final class DsCodeHelper {

    /**
     * 字母开头，仅含字母/数字/下划线/中划线，长度 2~64，大小写敏感
     */
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9_-]{1,63}$");

    /**
     * 随机码字符集：小写字母数字，去除易混淆字符 o/l/0/1
     */
    private static final String CHARSET = "abcdefghijkmnpqrstuvwxyz23456789";

    private static final int RANDOM_LENGTH = 6;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private DsCodeHelper() {
    }

    public static boolean isValidFormat(String code) {
        return code != null && CODE_PATTERN.matcher(code).matches();
    }

    /**
     * 生成 6 位随机码
     */
    public static String randomCode() {
        return randomCode(RANDOM_LENGTH, SECURE_RANDOM);
    }

    /**
     * 使用指定随机源逐位从字符集生成随机码
     */
    public static String randomCode(int length, Random random) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(CHARSET.charAt(random.nextInt(CHARSET.length())));
        }
        return sb.toString();
    }

}
