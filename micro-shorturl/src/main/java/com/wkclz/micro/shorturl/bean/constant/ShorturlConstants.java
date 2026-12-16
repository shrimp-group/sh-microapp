package com.wkclz.micro.shorturl.bean.constant;

import java.time.LocalDateTime;

/**
 * Description: 短网址模块常量
 * @author wangkaicun
 */
public interface ShorturlConstants {

    /**
     * 短码字符集（去除易混淆的 o/l/0/1，共 32 字符）
     */
    String CHARSET = "abcdefghijkmnpqrstuvwxyz23456789";

    /**
     * 随机短码最小长度
     */
    int MIN_CODE_LENGTH = 6;

    /**
     * 随机短码最大长度（冲突自动升位上限）
     */
    int MAX_CODE_LENGTH = 8;

    /**
     * 同一长度下随机短码生成重试次数
     */
    int RETRY_PER_LENGTH = 5;

    /**
     * 自定义短码最大长度
     */
    int MAX_CUSTOM_LENGTH = 16;

    /**
     * 允许设置的最大过期时间（2099-12-31 23:59:59，近似永久）
     */
    LocalDateTime MAX_EXPIRE_TIME = LocalDateTime.of(2099, 12, 31, 23, 59, 59);

    /**
     * 目标地址格式校验正则（仅允许 http/https）
     */
    String URL_REGEX = "^https?://\\S+$";

    /**
     * 短码缓存 key 前缀
     */
    String CACHE_KEY_PREFIX = "micro-shorturl:code:";

    /**
     * 公开跳转路径前缀
     */
    String REDIRECT_PATH = "/d/";

    /**
     * 负缓存占位值（短码不存在或已失效时写入）
     */
    String NEGATIVE_CACHE_VALUE = "N";

    /**
     * 正缓存 TTL（秒）
     */
    long CACHE_TTL_SECONDS = 3600L;

    /**
     * 负缓存 TTL（秒）
     */
    long NEGATIVE_TTL_SECONDS = 300L;

    /**
     * 404 提示页 HTML（UTF-8、居中样式、内联样式，无外部资源）
     */
    String NOT_FOUND_HTML = """
            <!DOCTYPE html>
            <html lang="zh-CN">
            <head>
                <meta charset="UTF-8">
                <title>404</title>
            </head>
            <body style="margin:0;height:100vh;display:flex;align-items:center;justify-content:center;background:#f7f8fa;font-family:'PingFang SC','Microsoft YaHei',Arial,sans-serif;">
                <div style="text-align:center;">
                    <div style="font-size:88px;font-weight:700;color:#2b2f36;line-height:1;">404</div>
                    <div style="font-size:18px;color:#6b7280;margin-top:16px;">链接不存在或已失效</div>
                </div>
            </body>
            </html>
            """;

}
