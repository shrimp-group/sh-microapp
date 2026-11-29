package com.wkclz.micro.fileos.bean.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * 枚举取值与 ContentType 映射测试（覆盖枚举构造与静态映射分支）
 */
class EnumsTest {

    @Test
    void ossSpEnumShouldReturnServiceNameAndDesc() {
        assertSame("AliOssService", OssSpEnum.ALI_OSS.getServiceName());
        assertSame("S3Service", OssSpEnum.AWS_S3.getServiceName());
        assertSame("S3Service", OssSpEnum.S3_COMPATIBLE.getServiceName());
        assertSame("S3Service", OssSpEnum.MINIO.getServiceName());
        assertSame("ali oss", OssSpEnum.ALI_OSS.getDesc());
    }

    @Test
    void uploadStatusEnumShouldReturnCodeAndDesc() {
        assertSame("UPLOADING", UploadStatusEnum.UPLOADING.getCode());
        assertSame("已完成", UploadStatusEnum.COMPLETED.getDesc());
        assertSame("ABORTED", UploadStatusEnum.ABORTED.getCode());
    }

    @Test
    void uploadTypeEnumShouldReturnCodeAndDesc() {
        assertSame("SIMPLE", UploadTypeEnum.SIMPLE.getCode());
        assertSame("分片上传", UploadTypeEnum.MULTIPART.getDesc());
        assertSame("PRESIGN", UploadTypeEnum.PRESIGN.getCode());
    }

    @Test
    void contentTypeEnumGettersShouldCoverAllConstants() {
        for (ContentTypeEnum c : ContentTypeEnum.values()) {
            org.junit.jupiter.api.Assertions.assertNotNull(c.getSub());
            org.junit.jupiter.api.Assertions.assertNotNull(c.getContentType());
            org.junit.jupiter.api.Assertions.assertNotNull(c.getContentType2());
        }
    }

    @Test
    void contentTypeBySubNameShouldFallBackToDefault() {
        // 已知后缀命中映射
        assertEquals("application/msword", ContentTypeEnum.getContentTypeBySubName(".doc"));
        // 未知后缀回退默认
        assertEquals("application/octet-stream", ContentTypeEnum.getContentTypeBySubName(".unknown-ext"));
        // 空值回退默认
        assertEquals("application/octet-stream", ContentTypeEnum.getContentTypeBySubName(null));
        assertEquals("application/octet-stream", ContentTypeEnum.getContentTypeBySubName(""));
        // DEFAULT 常量自身取值
        assertEquals("application/octet-stream", ContentTypeEnum.DEFAULT.getContentType());
    }

}
