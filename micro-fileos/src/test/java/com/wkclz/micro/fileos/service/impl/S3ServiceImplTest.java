package com.wkclz.micro.fileos.service.impl;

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
import org.mockito.MockSettings;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadResponse;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedUploadPartRequest;

import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * S3/S3 兼容实现测试（S3Client/S3Presigner 静态 builder 拦截，全部走 mock，不发起网络调用）
 */
@ExtendWith(MockitoExtension.class)
class S3ServiceImplTest {

    @Mock
    private PathHelper pathHelper;

    @InjectMocks
    private S3ServiceImpl service;

    private S3Client s3;

    private S3Presigner presigner;

    private MdmFileosBucket bucket;

    private static final MockSettings LENIENT = withSettings().lenient();

    @BeforeEach
    void setUp() {
        s3 = mock(S3Client.class, LENIENT);
        presigner = mock(S3Presigner.class, LENIENT);
        bucket = new MdmFileosBucket();
        bucket.setBucketName("bkt");
        bucket.setOssSp("AWS_S3");
        bucket.setEndpointOuter("https://outer.example.com");
        bucket.setEndpointInner("inner.example.com");
        bucket.setRegion("us-east-1");
        bucket.setAccessKey("ak");
        bucket.setSecretKey("sk");
    }

    private S3ClientBuilder clientBuilder() {
        S3ClientBuilder builder = mock(S3ClientBuilder.class, LENIENT);
        when(builder.region(any(Region.class))).thenReturn(builder);
        when(builder.endpointOverride(any(URI.class))).thenReturn(builder);
        when(builder.credentialsProvider(any())).thenReturn(builder);
        when(builder.build()).thenReturn(s3);
        return builder;
    }

    private S3Presigner.Builder presignerBuilder() {
        S3Presigner.Builder builder = mock(S3Presigner.Builder.class, LENIENT);
        when(builder.region(any(Region.class))).thenReturn(builder);
        when(builder.endpointOverride(any(URI.class))).thenReturn(builder);
        when(builder.credentialsProvider(any())).thenReturn(builder);
        when(builder.build()).thenReturn(presigner);
        return builder;
    }

    /**
     * 静态 builder 拦截资源包装（lenient 设置避免未用桩报错）
     */
    private static final class PresignedStub implements AutoCloseable {
        private final MockedStatic<S3Client> s3Static;
        private final MockedStatic<S3Presigner> presignerStatic;

        private PresignedStub(MockedStatic<S3Client> s3Static, MockedStatic<S3Presigner> presignerStatic,
                              S3ClientBuilder clientBuilder, S3Presigner.Builder presignerBuilder) {
            this.s3Static = s3Static;
            this.presignerStatic = presignerStatic;
            s3Static.when(S3Client::builder).thenReturn(clientBuilder);
            presignerStatic.when(S3Presigner::builder).thenReturn(presignerBuilder);
        }

        @Override
        public void close() {
            s3Static.close();
            presignerStatic.close();
        }
    }

    private PresignedStub withBoth() {
        return new PresignedStub(
            Mockito.mockStatic(S3Client.class, LENIENT),
            Mockito.mockStatic(S3Presigner.class, LENIENT),
            clientBuilder(), presignerBuilder());
    }

    private S3Exception s3Exception(String code) {
        S3Exception exception = mock(S3Exception.class, LENIENT);
        AwsErrorDetails details = mock(AwsErrorDetails.class, LENIENT);
        when(details.errorCode()).thenReturn(code);
        when(exception.awsErrorDetails()).thenReturn(details);
        return exception;
    }

    private CompletedPartInfo part(int number, String eTag) {
        CompletedPartInfo info = new CompletedPartInfo();
        info.setPartNumber(number);
        info.setETag(eTag);
        return info;
    }

    @Test
    void uploadShouldPutObjectAndSignPrivateFile() throws Exception {
        PresignedGetObjectRequest presigned = presignedGet("https://presign.example.com/bkt/f.jpg?sig=1");
        when(presigner.presignGetObject(any(software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest.class)))
            .thenReturn(presigned);
        MockMultipartFile file = new MockMultipartFile("file", "f.jpg", null, new byte[]{1, 2, 3});

        try (PresignedStub ignored = withBoth()) {
            RecordResp resp = service.upload(file, bucket, "f.jpg", "avatar", false);
            assertEquals("f.jpg", resp.getFileId());
            assertEquals("AWS_S3", resp.getOssSp());
            assertEquals("https://outer.example.com/bkt/f.jpg?sig=1", resp.getPreviewUrl());
        }
    }

    @Test
    void uploadShouldBuildDirectUrlForPublicFile() {
        MockMultipartFile file = new MockMultipartFile("file", "f.jpg", null, new byte[]{1, 2, 3});

        try (PresignedStub ignored = withBoth()) {
            RecordResp resp = service.upload(file, bucket, "public/f.jpg", "avatar", true);
            assertEquals("https://outer.example.com/public/f.jpg", resp.getPreviewUrl());
        }
    }

    @Test
    void uploadShouldThrowOnS3Exception() {
        doThrow(s3Exception("ERR")).when(s3).putObject(any(PutObjectRequest.class), any(RequestBody.class));
        MockMultipartFile file = new MockMultipartFile("file", "f.jpg", null, new byte[]{1});

        try (PresignedStub ignored = withBoth()) {
            assertThrows(ValidationException.class, () -> service.upload(file, bucket, "f.jpg", null, null));
        }
    }

    @Test
    void uploadShouldThrowOnIoException() throws java.io.IOException {
        org.springframework.web.multipart.MultipartFile file = mock(org.springframework.web.multipart.MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("f.jpg");
        when(file.getSize()).thenReturn(3L);
        when(file.getInputStream()).thenThrow(new java.io.IOException("boom"));

        try (PresignedStub ignored = withBoth()) {
            assertThrows(ValidationException.class, () -> service.upload(file, bucket, "f.jpg", null, null));
        }
    }

    @Test
    void signShouldPresignPrivateFile() throws Exception {
        PresignedGetObjectRequest presigned = presignedGet("https://presign.example.com/bkt/f.jpg?sig=1");
        when(presigner.presignGetObject(any(software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest.class)))
            .thenReturn(presigned);

        try (PresignedStub ignored = withBoth()) {
            String url = service.sign("f.jpg", bucket, 10, TimeUnit.MINUTES);
            assertEquals("https://outer.example.com/bkt/f.jpg?sig=1", url);
        }
    }

    @Test
    void signShouldPassThroughHttpUrl() {
        try (PresignedStub ignored = withBoth()) {
            String url = service.sign("https://host.com/bkt/f.jpg?q=1#frag", bucket, 10, TimeUnit.MINUTES);
            assertEquals("https://outer.example.com/bkt/f.jpg?q=1#frag", url);
        }
    }

    @Test
    void signShouldBuildDirectUrlForPublicFile() {
        try (PresignedStub ignored = withBoth()) {
            String url = service.sign("public/f.jpg", bucket, 10, TimeUnit.MINUTES);
            assertEquals("https://outer.example.com/public/f.jpg", url);
        }
    }

    @Test
    void signShouldThrowOnMalformedUrl() {
        try (PresignedStub ignored = withBoth()) {
            assertThrows(ValidationException.class,
                () -> service.sign("http://bad url.com/x", bucket, 10, TimeUnit.MINUTES));
        }
    }

    @Test
    void deleteShouldReturnFileCount() {
        when(s3.deleteObjects(any(DeleteObjectsRequest.class))).thenReturn(DeleteObjectsResponse.builder().build());

        try (PresignedStub ignored = withBoth()) {
            assertEquals(2, service.delete(List.of("a", "b"), bucket));
        }
    }

    @Test
    void deleteShouldThrowOnS3Exception() {
        doThrow(s3Exception("ERR")).when(s3).deleteObjects(any(DeleteObjectsRequest.class));

        try (PresignedStub ignored = withBoth()) {
            assertThrows(ValidationException.class, () -> service.delete(List.of("a"), bucket));
        }
    }

    @Test
    void presignUploadShouldBuildPutUrl() throws Exception {
        PresignedPutObjectRequest presigned = presignedPut("https://presign.example.com/bkt/f.jpg?put=1");
        when(presigner.presignPutObject(any(software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest.class)))
            .thenReturn(presigned);

        try (PresignedStub ignored = withBoth()) {
            PresignUploadResp resp = service.presignUpload("f.jpg", bucket, "image/jpeg", 30);
            assertEquals("f.jpg", resp.getFileId());
            assertEquals("image/jpeg", resp.getContentType());
            assertEquals(30, resp.getExpireMinutes());
            assertTrue(resp.getPresignUrl().startsWith("https://outer.example.com/bkt/f.jpg?"));
        }
    }

    @Test
    void presignUploadShouldHandleNullContentType() throws Exception {
        PresignedPutObjectRequest presigned = presignedPut("https://presign.example.com/bkt/f.jpg?put=1");
        when(presigner.presignPutObject(any(software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest.class)))
            .thenReturn(presigned);

        try (PresignedStub ignored = withBoth()) {
            PresignUploadResp resp = service.presignUpload("f.jpg", bucket, null, 30);
            assertEquals(null, resp.getContentType());
        }
    }

    @Test
    void presignUploadShouldThrowWhenGenerateFails() {
        when(presigner.presignPutObject(any(software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest.class)))
            .thenThrow(new RuntimeException("boom"));

        try (PresignedStub ignored = withBoth()) {
            assertThrows(ValidationException.class, () -> service.presignUpload("f.jpg", bucket, null, 30));
        }
    }

    @Test
    void initMultipartUploadShouldReturnPresignedParts() throws Exception {
        CreateMultipartUploadResponse createResponse = mock(CreateMultipartUploadResponse.class, LENIENT);
        when(createResponse.uploadId()).thenReturn("up-1");
        when(s3.createMultipartUpload(any(CreateMultipartUploadRequest.class))).thenReturn(createResponse);
        PresignedUploadPartRequest presigned = presignedPart("https://presign.example.com/bkt/f.jpg?part=1");
        when(presigner.presignUploadPart(any(software.amazon.awssdk.services.s3.presigner.model.UploadPartPresignRequest.class)))
            .thenReturn(presigned);

        try (PresignedStub ignored = withBoth()) {
            var resp = service.initMultipartUpload("f.jpg", bucket, "image/jpeg", 2, 60);
            assertEquals("up-1", resp.getUploadId());
            assertEquals(2, resp.getParts().size());
            assertEquals(1, resp.getParts().get(0).getPartNumber());
        }
    }

    @Test
    void initMultipartUploadShouldThrowOnS3Exception() {
        doThrow(s3Exception("ERR")).when(s3).createMultipartUpload(any(CreateMultipartUploadRequest.class));

        try (PresignedStub ignored = withBoth()) {
            assertThrows(ValidationException.class,
                () -> service.initMultipartUpload("f.jpg", bucket, null, 1, 60));
        }
    }

    @Test
    void completeMultipartUploadShouldComplete() {
        try (PresignedStub ignored = withBoth()) {
            service.completeMultipartUpload("up-1", "f.jpg", bucket, List.of(part(1, "etag1")));
            Mockito.verify(s3).completeMultipartUpload(any(software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest.class));
        }
    }

    @Test
    void completeMultipartUploadShouldThrowOnS3Exception() {
        doThrow(s3Exception("ERR"))
            .when(s3).completeMultipartUpload(any(software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest.class));

        try (PresignedStub ignored = withBoth()) {
            assertThrows(ValidationException.class,
                () -> service.completeMultipartUpload("up-1", "f.jpg", bucket, List.of(part(1, "etag1"))));
        }
    }

    @Test
    void abortMultipartUploadShouldAbort() {
        try (PresignedStub ignored = withBoth()) {
            service.abortMultipartUpload("up-1", "f.jpg", bucket);
            Mockito.verify(s3).abortMultipartUpload(any(software.amazon.awssdk.services.s3.model.AbortMultipartUploadRequest.class));
        }
    }

    @Test
    void abortMultipartUploadShouldThrowOnS3Exception() {
        doThrow(s3Exception("ERR"))
            .when(s3).abortMultipartUpload(any(software.amazon.awssdk.services.s3.model.AbortMultipartUploadRequest.class));

        try (PresignedStub ignored = withBoth()) {
            assertThrows(ValidationException.class, () -> service.abortMultipartUpload("up-1", "f.jpg", bucket));
        }
    }

    @Test
    void downloadShouldReturnObjectContent() {
        ResponseInputStream<software.amazon.awssdk.services.s3.model.GetObjectResponse> stream = mockResponseStream();
        when(s3.getObject(any(GetObjectRequest.class))).thenReturn(stream);

        try (PresignedStub ignored = withBoth()) {
            InputStream is = service.download("f.jpg", bucket);
            assertNotNull(is);
        }
    }

    @Test
    void downloadShouldThrowOnS3Exception() {
        doThrow(s3Exception("ERR")).when(s3).getObject(any(GetObjectRequest.class));

        try (PresignedStub ignored = withBoth()) {
            assertThrows(ValidationException.class, () -> service.download("f.jpg", bucket));
        }
    }

    @Test
    void rangeDownloadShouldReturnObjectContent() {
        ResponseInputStream<software.amazon.awssdk.services.s3.model.GetObjectResponse> stream = mockResponseStream();
        when(s3.getObject(any(GetObjectRequest.class))).thenReturn(stream);

        try (PresignedStub ignored = withBoth()) {
            InputStream is = service.download("f.jpg", bucket, 10L, 100L);
            assertNotNull(is);
        }
    }

    @Test
    void rangeDownloadShouldThrowOnS3Exception() {
        doThrow(s3Exception("ERR")).when(s3).getObject(any(GetObjectRequest.class));

        try (PresignedStub ignored = withBoth()) {
            assertThrows(ValidationException.class, () -> service.download("f.jpg", bucket, 10L, 100L));
        }
    }

    @Test
    void destroyShouldClosePresignersAndClients() throws Exception {
        try (PresignedStub ignored = withBoth()) {
            // 先触发客户端与 presigner 创建
            when(s3.getObject(any(GetObjectRequest.class))).thenReturn(mockResponseStream());
            PresignedGetObjectRequest presigned = presignedGet("https://presign.example.com/bkt/f.jpg?sig=1");
            when(presigner.presignGetObject(any(software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest.class)))
                .thenReturn(presigned);
            service.download("f.jpg", bucket);
            service.sign("f.jpg", bucket, 10, TimeUnit.MINUTES);

            service.destroy();
            Mockito.verify(presigner).close();
            Mockito.verify(s3).close();
        }
    }

    private ResponseInputStream<software.amazon.awssdk.services.s3.model.GetObjectResponse> mockResponseStream() {
        // ResponseInputStream 构造要求非空 Abortable，直接 mock
        return mock(ResponseInputStream.class, LENIENT);
    }

    private PresignedGetObjectRequest presignedGet(String url) throws Exception {
        PresignedGetObjectRequest request = mock(PresignedGetObjectRequest.class, LENIENT);
        when(request.url()).thenReturn(new URL(url));
        return request;
    }

    private PresignedPutObjectRequest presignedPut(String url) throws Exception {
        PresignedPutObjectRequest request = mock(PresignedPutObjectRequest.class, LENIENT);
        when(request.url()).thenReturn(new URL(url));
        return request;
    }

    private PresignedUploadPartRequest presignedPart(String url) throws Exception {
        PresignedUploadPartRequest request = mock(PresignedUploadPartRequest.class, LENIENT);
        when(request.url()).thenReturn(new URL(url));
        return request;
    }

}
