package com.wkclz.micro.fileos.utils;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * OssUtil 文件名安全处理与 ContentType 解析测试
 */
class OssUtilTest {

    @Test
    void instantiationShouldBeAllowedForCoverage() {
        // 默认构造器行覆盖
        org.junit.jupiter.api.Assertions.assertNotNull(new OssUtil());
    }

    @Test
    void getContentTypeShouldHandleNullAndKnownAndUnknown() {
        assertEquals("application/octet-stream", OssUtil.getContentType(null));
        assertEquals("application/msword", OssUtil.getContentType("a.doc"));
        assertEquals("application/octet-stream", OssUtil.getContentType("a.unknown-ext"));
        // 无扩展名（无点）
        assertEquals("application/octet-stream", OssUtil.getContentType("filename"));
    }

    @Test
    void getExtNameShouldHandleBlankAndDot() {
        assertNull(OssUtil.getExtName(null));
        assertNull(OssUtil.getExtName(""));
        assertNull(OssUtil.getExtName("no-dot"));
        assertNull(OssUtil.getExtName("trailing."));
        assertEquals("jpg", OssUtil.getExtName("photo.JPG"));
    }

    @Test
    void removeProAndEnCodeShouldStripUrlAndEncodeDoubleByte() {
        assertNull(OssUtil.removeProAndEnCode((String) null));
        // 带协议 URL 前缀剥离
        assertEquals("bucket/path/a.jpg", OssUtil.removeProAndEnCode("https://host/bucket/path/a.jpg"));
        // 双斜杠前缀剥离两次
        assertEquals("path/a.jpg", OssUtil.removeProAndEnCode("//path/a.jpg"));
        // 双字节字符 URL 编码
        assertEquals("path/%E6%96%87%E4%BB%B6.jpg", OssUtil.removeProAndEnCode("path/文件.jpg"));
        // 普通串原样返回
        assertEquals("plain/path.jpg", OssUtil.removeProAndEnCode("plain/path.jpg"));
        // 批量处理
        List<String> list = OssUtil.removeProAndEnCode(java.util.Arrays.asList("https://host/b/x.jpg", null));
        assertEquals("b/x.jpg", list.get(0));
        assertNull(list.get(1));
    }

    @Test
    void sanitizeFileNameShouldReplaceIllegalChars() {
        assertNull(OssUtil.sanitizeFileName(null));
        assertEquals("a_b", OssUtil.sanitizeFileName("a/b"));
        assertEquals("a_b", OssUtil.sanitizeFileName("a\\b"));
        assertEquals("a_b", OssUtil.sanitizeFileName("a..b"));
        assertEquals("a_b_", OssUtil.sanitizeFileName("a(b)"));
        assertEquals("a_b_c_d", OssUtil.sanitizeFileName("a+b;c&d"));
        assertEquals("normal.jpg", OssUtil.sanitizeFileName("normal.jpg"));
    }

}
