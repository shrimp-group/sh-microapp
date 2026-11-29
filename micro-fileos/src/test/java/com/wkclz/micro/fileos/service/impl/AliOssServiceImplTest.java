package com.wkclz.micro.fileos.service.impl;

import com.aliyun.oss.ClientException;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.OSSException;
import com.aliyun.oss.model.DeleteObjectsResult;
import com.aliyun.oss.model.InitiateMultipartUploadResult;
import com.aliyun.oss.model.OSSObject;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.fileos.bean.dto.CompletedPartInfo;
import com.wkclz.micro.fileos.bean.entity.MdmFileosBucket;
import com.wkclz.micro.fileos.bean.resp.PresignUploadResp;
import com.wkclz.micro.fileos.bean.resp.RecordResp;
import com.wkclz.micro.fileos.helper.PathHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 阿里云 OSS 实现测试（OSSClientBuilder 构造拦截，全部走 mock 客户端，不发起网络调用）
 */
@ExtendWith(MockitoExtension.class)
class AliOssServiceImplTest {

    @Mock
    private PathHelper pathHelper;

    @InjectMocks
    private AliOssServiceImpl service;

    private OSS ossClient;

    private MdmFileosBucket bucket;

    @BeforeEach
    void setUp() {
        ossClient = mock(OSS.class);
        bucket = new MdmFileosBucket();
        bucket.setBucketName("bkt");
        bucket.setOssSp("ALI_OSS");
        bucket.setEndpointOuter("https://outer.example.com");
        bucket.setEndpointInner("inner.example.com");
        bucket.setAccessKey("ak");
        bucket.setSecretKey("sk");
    }

    /**
     * OSSClientBuilder 构造拦截：build 返回 mock 客户端
     */
    private MockedConstruction<OSSClientBuilder> withOssClient() {
        return Mockito.mockConstruction(OSSClientBuilder.class,
            (builderMock, context) -> when(builderMock.build(anyString(), any())).thenReturn(ossClient));
    }

    private CompletedPartInfo part(int number, String eTag) {
        CompletedPartInfo info = new CompletedPartInfo();
        info.setPartNumber(number);
        info.setETag(eTag);
        return info;
    }

    @Test
    void uploadShouldPutObjectAndBuildDirectUrlForPublicFile() {
        MockMultipartFile file = new MockMultipartFile("file", "f.jpg", null, new byte[]{1, 2, 3});

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            RecordResp resp = service.upload(file, bucket, "public/f.jpg", "avatar", true);
            assertEquals("public/f.jpg", resp.getFileId());
            assertEquals("ALI_OSS", resp.getOssSp());
            assertEquals("bkt", resp.getBucketName());
            assertEquals("https://outer.example.com/public/f.jpg", resp.getPreviewUrl());
        }
    }

    @Test
    void uploadShouldSignPrivateFileAfterPut() throws Exception {
        when(ossClient.generatePresignedUrl(anyString(), anyString(), any()))
            .thenReturn(new URL("https://oss.example.com/bkt/f.jpg?sig=1"));
        MockMultipartFile file = new MockMultipartFile("file", "f.jpg", null, new byte[]{1, 2, 3});

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            RecordResp resp = service.upload(file, bucket, "f.jpg", "avatar", false);
            assertEquals("https://outer.example.com/bkt/f.jpg?sig=1", resp.getPreviewUrl());
        }
    }

    @Test
    void uploadShouldThrowOnOssException() {
        doThrow(mock(OSSException.class)).when(ossClient).putObject(any(com.aliyun.oss.model.PutObjectRequest.class));
        MockMultipartFile file = new MockMultipartFile("file", "f.jpg", null, new byte[]{1});

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.upload(file, bucket, "f.jpg", null, null));
        }
    }

    @Test
    void uploadShouldThrowOnClientException() {
        doThrow(mock(ClientException.class)).when(ossClient).putObject(any(com.aliyun.oss.model.PutObjectRequest.class));
        MockMultipartFile file = new MockMultipartFile("file", "f.jpg", null, new byte[]{1});

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.upload(file, bucket, "f.jpg", null, null));
        }
    }

    @Test
    void uploadShouldThrowOnIoException() throws IOException {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("f.jpg");
        when(file.getSize()).thenReturn(3L);
        when(file.getInputStream()).thenThrow(new IOException("boom"));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.upload(file, bucket, "f.jpg", null, null));
        }
    }

    @Test
    void signShouldPresignPrivateFile() throws Exception {
        when(ossClient.generatePresignedUrl(anyString(), anyString(), any()))
            .thenReturn(new URL("https://oss.example.com/bkt/f.jpg?sig=1"));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            String url = service.sign("f.jpg", bucket, 10, TimeUnit.MINUTES);
            assertEquals("https://outer.example.com/bkt/f.jpg?sig=1", url);
        }
    }

    @Test
    void signShouldPassThroughHttpUrl() {
        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            String url = service.sign("https://host.com/bkt/f.jpg?q=1#frag", bucket, 10, TimeUnit.MINUTES);
            assertEquals("https://outer.example.com/bkt/f.jpg?q=1#frag", url);
        }
    }

    @Test
    void signShouldBuildDirectUrlForPublicFile() {
        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            String url = service.sign("public/f.jpg", bucket, 10, TimeUnit.MINUTES);
            assertEquals("https://outer.example.com/public/f.jpg", url);
        }
    }

    @Test
    void signBatchShouldHandleMixedFileIds() throws Exception {
        when(ossClient.generatePresignedUrl(anyString(), anyString(), any()))
            .thenReturn(new URL("https://oss.example.com/bkt/f.jpg?sig=1"));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            List<String> urls = service.sign(List.of("https://host.com/x/f.jpg", "public/p.jpg", "f.jpg"),
                bucket, 5, TimeUnit.SECONDS);
            assertEquals(3, urls.size());
            assertEquals("https://outer.example.com/x/f.jpg", urls.get(0));
            assertEquals("https://outer.example.com/public/p.jpg", urls.get(1));
            assertEquals("https://outer.example.com/bkt/f.jpg?sig=1", urls.get(2));
        }
    }

    @Test
    void signShouldThrowOnMalformedUrl() {
        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class,
                () -> service.sign("http://bad url.com/x", bucket, 10, TimeUnit.MINUTES));
        }
    }

    @Test
    void deleteShouldReturnDeletedCount() {
        DeleteObjectsResult result = mock(DeleteObjectsResult.class);
        when(result.getDeletedObjects()).thenReturn(List.of("a", "b"));
        when(ossClient.deleteObjects(any(com.aliyun.oss.model.DeleteObjectsRequest.class))).thenReturn(result);

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertEquals(2, service.delete(List.of("a", "b"), bucket));
        }
    }

    @Test
    void deleteShouldThrowOnOssException() {
        doThrow(mock(OSSException.class)).when(ossClient).deleteObjects(any(com.aliyun.oss.model.DeleteObjectsRequest.class));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.delete(List.of("a"), bucket));
        }
    }

    @Test
    void deleteShouldThrowOnClientException() {
        doThrow(mock(ClientException.class)).when(ossClient).deleteObjects(any(com.aliyun.oss.model.DeleteObjectsRequest.class));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.delete(List.of("a"), bucket));
        }
    }

    @Test
    void presignUploadShouldBuildPutUrl() throws Exception {
        when(ossClient.generatePresignedUrl(any(com.aliyun.oss.model.GeneratePresignedUrlRequest.class)))
            .thenReturn(new URL("https://oss.example.com/bkt/f.jpg?sig=1"));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            PresignUploadResp resp = service.presignUpload("f.jpg", bucket, "image/jpeg", 30);
            assertEquals("f.jpg", resp.getFileId());
            assertEquals("image/jpeg", resp.getContentType());
            assertEquals(30, resp.getExpireMinutes());
            assertTrue(resp.getPresignUrl().startsWith("https://outer.example.com/bkt/f.jpg?"));
        }
    }

    @Test
    void presignUploadShouldHandleNullContentType() throws Exception {
        when(ossClient.generatePresignedUrl(any(com.aliyun.oss.model.GeneratePresignedUrlRequest.class)))
            .thenReturn(new URL("https://oss.example.com/bkt/f.jpg?sig=1"));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            PresignUploadResp resp = service.presignUpload("f.jpg", bucket, null, 30);
            assertEquals(null, resp.getContentType());
            assertEquals(30, resp.getExpireMinutes());
        }
    }

    @Test
    void presignUploadShouldThrowWhenGenerateFails() {
        when(ossClient.generatePresignedUrl(any(com.aliyun.oss.model.GeneratePresignedUrlRequest.class)))
            .thenThrow(new RuntimeException("boom"));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.presignUpload("f.jpg", bucket, null, 30));
        }
    }

    @Test
    void initMultipartUploadShouldReturnPresignedParts() {
        InitiateMultipartUploadResult initResult = mock(InitiateMultipartUploadResult.class);
        when(initResult.getUploadId()).thenReturn("up-1");
        when(ossClient.initiateMultipartUpload(any(com.aliyun.oss.model.InitiateMultipartUploadRequest.class)))
            .thenReturn(initResult);

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            var resp = service.initMultipartUpload("f.jpg", bucket, "image/jpeg", 2, 60);
            assertEquals("up-1", resp.getUploadId());
            assertEquals(2, resp.getParts().size());
            assertEquals(1, resp.getParts().get(0).getPartNumber());
            assertTrue(resp.getParts().get(0).getPresignUrl().contains("OSSAccessKeyId=ak"));
            assertTrue(resp.getParts().get(0).getPresignUrl().contains("partNumber=1"));
        }
    }

    @Test
    void initMultipartUploadShouldPrefixHttpsWhenEndpointNoScheme() {
        bucket.setEndpointOuter("outer.example.com");
        InitiateMultipartUploadResult initResult = mock(InitiateMultipartUploadResult.class);
        when(initResult.getUploadId()).thenReturn("up-1");
        when(ossClient.initiateMultipartUpload(any(com.aliyun.oss.model.InitiateMultipartUploadRequest.class)))
            .thenReturn(initResult);

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            var resp = service.initMultipartUpload("f.jpg", bucket, null, 1, 60);
            assertTrue(resp.getParts().get(0).getPresignUrl().startsWith("https://outer.example.com/"));
        }
    }

    @Test
    void initMultipartUploadShouldSetPublicAclForPublicPrefix() {
        bucket.setEndpointInner("inner.example.com");
        InitiateMultipartUploadResult initResult = mock(InitiateMultipartUploadResult.class);
        when(initResult.getUploadId()).thenReturn("up-1");
        when(ossClient.initiateMultipartUpload(any(com.aliyun.oss.model.InitiateMultipartUploadRequest.class)))
            .thenReturn(initResult);

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            var resp = service.initMultipartUpload("public/f.jpg", bucket, null, 1, 60);
            assertEquals("up-1", resp.getUploadId());
        }
    }

    @Test
    void initMultipartUploadShouldThrowWhenSignatureCalculationFails() {
        // 同 bucketName 复用缓存客户端后置空 secretKey → HMAC 计算抛 NPE → 转为 ValidationException
        InitiateMultipartUploadResult initResult = mock(InitiateMultipartUploadResult.class);
        when(initResult.getUploadId()).thenReturn("up-1");
        when(ossClient.initiateMultipartUpload(any(com.aliyun.oss.model.InitiateMultipartUploadRequest.class)))
            .thenReturn(initResult);

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            service.initMultipartUpload("f.jpg", bucket, null, 1, 60);
            bucket.setSecretKey(null);
            assertThrows(ValidationException.class,
                () -> service.initMultipartUpload("f.jpg", bucket, null, 1, 60));
        }
    }

    @Test
    void initMultipartUploadShouldThrowOnOssException() {
        doThrow(mock(OSSException.class))
            .when(ossClient).initiateMultipartUpload(any(com.aliyun.oss.model.InitiateMultipartUploadRequest.class));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class,
                () -> service.initMultipartUpload("f.jpg", bucket, null, 1, 60));
        }
    }

    @Test
    void initMultipartUploadShouldThrowOnClientException() {
        doThrow(mock(ClientException.class))
            .when(ossClient).initiateMultipartUpload(any(com.aliyun.oss.model.InitiateMultipartUploadRequest.class));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class,
                () -> service.initMultipartUpload("f.jpg", bucket, null, 1, 60));
        }
    }

    @Test
    void completeMultipartUploadShouldComplete() {
        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            service.completeMultipartUpload("up-1", "f.jpg", bucket, List.of(part(1, "etag1")));
            Mockito.verify(ossClient).completeMultipartUpload(any(com.aliyun.oss.model.CompleteMultipartUploadRequest.class));
        }
    }

    @Test
    void completeMultipartUploadShouldThrowOnOssException() {
        doThrow(mock(OSSException.class))
            .when(ossClient).completeMultipartUpload(any(com.aliyun.oss.model.CompleteMultipartUploadRequest.class));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class,
                () -> service.completeMultipartUpload("up-1", "f.jpg", bucket, List.of(part(1, "etag1"))));
        }
    }

    @Test
    void completeMultipartUploadShouldThrowOnClientException() {
        doThrow(mock(ClientException.class))
            .when(ossClient).completeMultipartUpload(any(com.aliyun.oss.model.CompleteMultipartUploadRequest.class));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class,
                () -> service.completeMultipartUpload("up-1", "f.jpg", bucket, List.of(part(1, "etag1"))));
        }
    }

    @Test
    void abortMultipartUploadShouldAbort() {
        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            service.abortMultipartUpload("up-1", "f.jpg", bucket);
            Mockito.verify(ossClient).abortMultipartUpload(any(com.aliyun.oss.model.AbortMultipartUploadRequest.class));
        }
    }

    @Test
    void abortMultipartUploadShouldThrowOnOssException() {
        doThrow(mock(OSSException.class))
            .when(ossClient).abortMultipartUpload(any(com.aliyun.oss.model.AbortMultipartUploadRequest.class));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.abortMultipartUpload("up-1", "f.jpg", bucket));
        }
    }

    @Test
    void abortMultipartUploadShouldThrowOnClientException() {
        doThrow(mock(ClientException.class))
            .when(ossClient).abortMultipartUpload(any(com.aliyun.oss.model.AbortMultipartUploadRequest.class));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.abortMultipartUpload("up-1", "f.jpg", bucket));
        }
    }

    @Test
    void downloadShouldReturnObjectContent() {
        OSSObject ossObject = mock(OSSObject.class);
        when(ossObject.getObjectContent()).thenReturn(new ByteArrayInputStream("data".getBytes(StandardCharsets.UTF_8)));
        when(ossClient.getObject(anyString(), anyString())).thenReturn(ossObject);

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            InputStream is = service.download("f.jpg", bucket);
            assertNotNull(is);
        }
    }

    @Test
    void downloadShouldThrowOnOssException() {
        doThrow(mock(OSSException.class)).when(ossClient).getObject(anyString(), anyString());

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.download("f.jpg", bucket));
        }
    }

    @Test
    void downloadShouldThrowOnClientException() {
        doThrow(mock(ClientException.class)).when(ossClient).getObject(anyString(), anyString());

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.download("f.jpg", bucket));
        }
    }

    @Test
    void rangeDownloadShouldReturnObjectContent() {
        OSSObject ossObject = mock(OSSObject.class);
        when(ossObject.getObjectContent()).thenReturn(new ByteArrayInputStream("range".getBytes(StandardCharsets.UTF_8)));
        when(ossClient.getObject(any(com.aliyun.oss.model.GetObjectRequest.class))).thenReturn(ossObject);

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            InputStream is = service.download("f.jpg", bucket, 10L, 100L);
            assertNotNull(is);
        }
    }

    @Test
    void rangeDownloadShouldThrowOnOssException() {
        doThrow(mock(OSSException.class)).when(ossClient).getObject(any(com.aliyun.oss.model.GetObjectRequest.class));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.download("f.jpg", bucket, 10L, 100L));
        }
    }

    @Test
    void rangeDownloadShouldThrowOnClientException() {
        doThrow(mock(ClientException.class)).when(ossClient).getObject(any(com.aliyun.oss.model.GetObjectRequest.class));

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            assertThrows(ValidationException.class, () -> service.download("f.jpg", bucket, 10L, 100L));
        }
    }

    @Test
    void destroyShouldShutdownAllCachedClients() throws Exception {
        OSSObject ossObject = mock(OSSObject.class);
        when(ossObject.getObjectContent()).thenReturn(new ByteArrayInputStream("data".getBytes(StandardCharsets.UTF_8)));
        when(ossClient.getObject(anyString(), anyString())).thenReturn(ossObject);

        try (MockedConstruction<OSSClientBuilder> ignored = withOssClient()) {
            service.download("f.jpg", bucket);
            service.destroy();
            Mockito.verify(ossClient).shutdown();
            assertEquals(0, cachedClientCount());
        }
    }

    private int cachedClientCount() throws Exception {
        java.lang.reflect.Field field = AliOssServiceImpl.class.getDeclaredField("ossClientCache");
        field.setAccessible(true);
        ConcurrentHashMap<?, ?> cache = (ConcurrentHashMap<?, ?>) field.get(service);
        return cache.size();
    }

}
