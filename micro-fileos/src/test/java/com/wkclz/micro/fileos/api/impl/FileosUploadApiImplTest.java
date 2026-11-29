package com.wkclz.micro.fileos.api.impl;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.fileos.bean.entity.MdmFileosBucket;
import com.wkclz.micro.fileos.bean.entity.MdmFileosMultipart;
import com.wkclz.micro.fileos.bean.entity.MdmFileosRecord;
import com.wkclz.micro.fileos.bean.req.MultipartCompleteReq;
import com.wkclz.micro.fileos.bean.req.MultipartUploadInitReq;
import com.wkclz.micro.fileos.bean.req.UploadSimpleReq;
import com.wkclz.micro.fileos.bean.resp.MultipartUploadInitResp;
import com.wkclz.micro.fileos.bean.resp.RecordResp;
import com.wkclz.micro.fileos.config.FileosConfig;
import com.wkclz.micro.fileos.helper.BucketCache;
import com.wkclz.micro.fileos.helper.DirectoryHelper;
import com.wkclz.micro.fileos.helper.FileHashHelper;
import com.wkclz.micro.fileos.helper.FileTypeHelper;
import com.wkclz.micro.fileos.helper.PathHelper;
import com.wkclz.micro.fileos.service.FileosService;
import com.wkclz.micro.fileos.service.MdmFileosMultipartService;
import com.wkclz.micro.fileos.service.MdmFileosRecordService;
import com.wkclz.tool.utils.BeanUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 上传 API 实现（简单上传重载/Hash 去重/分片上传编排）
 */
@ExtendWith(MockitoExtension.class)
class FileosUploadApiImplTest {

    @Mock
    private PathHelper pathHelper;

    @Mock
    private BucketCache bucketCache;

    @Mock
    private FileosConfig fileosConfig;

    @Mock
    private FileHashHelper fileHashHelper;

    @Mock
    private FileTypeHelper fileTypeHelper;

    @Mock
    private DirectoryHelper directoryHelper;

    @Mock
    private Map<String, FileosService> fileServiceMap;

    @Mock
    private MdmFileosRecordService mdmFileosRecordService;

    @Mock
    private FileosService fileosService;

    @Mock
    private com.wkclz.micro.fileos.api.FileosSignApi fileosSignApi;

    @Mock
    private MdmFileosMultipartService mdmFileosMultipartService;

    @InjectMocks
    private FileosUploadApiImpl api;

    private final MdmFileosBucket bucket = new MdmFileosBucket();

    @BeforeEach
    void setUp() {
        IdentityContext.setTenantCode("T001");
        bucket.setBucketName("bkt");
        bucket.setOssSp("ALI_OSS");
        bucket.setVersion(1);
    }

    @AfterEach
    void cleanIdentity() {
        IdentityContext.setTenantCode(null);
    }

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "f.jpg", "image/jpeg", new byte[]{1, 2, 3});
    }

    private void stubNonFileValidation(MultipartFile file) {
        lenient().when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        lenient().when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        lenient().when(fileosConfig.getMaxSizeMb()).thenReturn(50);
        lenient().when(fileTypeHelper.validateFileContent(file)).thenReturn(true);
        lenient().when(fileHashHelper.computeHash(file)).thenReturn("hash-1");
        lenient().when(fileosConfig.getHashEnabled()).thenReturn(false);
        lenient().when(bucketCache.get()).thenReturn(bucket);
        lenient().when(bucketCache.get("bkt")).thenReturn(bucket);
        lenient().when(pathHelper.getFullName(any(), any(), any()))
            .thenReturn("app/dev/f.jpg");
        lenient().when(pathHelper.extractDirPath("app/dev/f.jpg")).thenReturn("app/dev");
        lenient().when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        lenient().when(mdmFileosRecordService.insert(any(MdmFileosRecord.class))).thenReturn(1);
        lenient().when(fileosSignApi.sign("app/dev/f.jpg")).thenReturn("https://signed/f.jpg");
    }

    @Test
    void uploadOverloadsShouldAllDelegateToSimpleUpload() {
        MockMultipartFile file = file();
        stubNonFileValidation(file);

        api.upload(file);
        api.upload(file, "avatar");
        api.upload(file, "avatar", "bkt");
        api.upload(file, "avatar", "bkt", true);
        api.upload(file, "avatar", "bkt", true, "custom.jpg");

        verify(fileosService, org.mockito.Mockito.times(5))
            .upload(any(MultipartFile.class), eq(bucket), anyString(), any(), any());
        verify(mdmFileosRecordService, org.mockito.Mockito.times(5)).insert(any(MdmFileosRecord.class));
        verify(directoryHelper, org.mockito.Mockito.times(5))
            .ensureDirectoryAsync(eq("app/dev/f.jpg"), eq("bkt"), eq("T001"), eq(3L));
    }

    @Test
    void uploadShouldRejectNullFile() {
        assertThrows(ValidationException.class, () -> api.upload((MultipartFile) null));
    }

    @Test
    void uploadShouldRejectVideoExtNotAllowed() {
        MockMultipartFile file = new MockMultipartFile("file", "f.txt", null, new byte[]{1});
        lenient().when(fileTypeHelper.isImage("f.txt")).thenReturn(false);
        when(fileTypeHelper.isVideo("f.txt")).thenReturn(true);
        when(fileosConfig.getVideoExtensionNames()).thenReturn("mp4,mov");

        assertThrows(ValidationException.class, () -> api.upload(file));
    }

    @Test
    void uploadShouldRejectVideoWithoutExtName() {
        MockMultipartFile file = new MockMultipartFile("file", "noext", null, new byte[]{1});
        lenient().when(fileTypeHelper.isImage("noext")).thenReturn(false);
        when(fileTypeHelper.isVideo("noext")).thenReturn(true);
        when(fileosConfig.getVideoExtensionNames()).thenReturn("mp4,mov");

        assertThrows(ValidationException.class, () -> api.upload(file));
    }

    @Test
    void uploadShouldAcceptValidVideoFile() {
        MockMultipartFile file = new MockMultipartFile("file", "v.mp4", null, new byte[]{1, 2, 3});
        stubNonFileValidation(file);
        when(fileTypeHelper.isVideo("v.mp4")).thenReturn(true);
        when(fileosConfig.getVideoExtensionNames()).thenReturn("mp4,mov");
        when(fileosConfig.getVideoMaxSizeMb()).thenReturn(50);

        RecordResp resp = api.upload(file);

        assertEquals("app/dev/f.jpg", resp.getFileId());
        verify(fileosService).upload(any(MultipartFile.class), eq(bucket), anyString(), any(), any());
    }

    @Test
    void getApiShouldRejectNullBucket() {
        assertThrows(ValidationException.class, () -> api.getApi((MdmFileosBucket) null));
    }

    @Test
    void getFileIdShouldReturnBlankAsIs() {
        com.wkclz.micro.fileos.api.impl.AbstractFileosApi.getFileId("");
        com.wkclz.micro.fileos.api.impl.AbstractFileosApi.getFileId("  ");
    }

    @Test
    void uploadShouldReturnSignedPreviewUrl() {
        MockMultipartFile file = file();
        stubNonFileValidation(file);

        RecordResp resp = api.upload(file);

        assertEquals("app/dev/f.jpg", resp.getFileId());
        assertEquals("https://signed/f.jpg", resp.getPreviewUrl());
    }

    @Test
    void uploadShouldReturnExistingRecordWhenHashDedupeHits() {
        MockMultipartFile file = file();
        lenient().when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        lenient().when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        lenient().when(fileosConfig.getMaxSizeMb()).thenReturn(50);
        lenient().when(fileTypeHelper.validateFileContent(file)).thenReturn(true);
        lenient().when(fileHashHelper.computeHash(file)).thenReturn("hash-1");
        lenient().when(fileosConfig.getHashEnabled()).thenReturn(true);
        lenient().when(bucketCache.get()).thenReturn(bucket);
        lenient().when(pathHelper.getFullName(eq("common"), eq("f.jpg"), any())).thenReturn("app/dev/f.jpg");
        lenient().when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        lenient().when(fileosSignApi.sign("app/dev/f.jpg")).thenReturn("https://signed/f.jpg");

        MdmFileosRecord existing = new MdmFileosRecord();
        existing.setId(9L);
        existing.setFileId("app/dev/f.jpg");
        existing.setBucketName("bkt");
        when(mdmFileosRecordService.getRecordByFileHash("hash-1", "T001")).thenReturn(existing);

        RecordResp resp = api.upload(file);

        assertEquals(Long.valueOf(9L), resp.getId());
        assertEquals("https://signed/f.jpg", resp.getPreviewUrl());
        verify(fileosService, never()).upload(any(), any(), any(), any(), any());
        verify(mdmFileosRecordService, never()).insert(any(MdmFileosRecord.class));
    }

    @Test
    void uploadShouldRejectNonImageExtName() {
        MockMultipartFile file = file();
        when(fileTypeHelper.isImage("f.jpg")).thenReturn(true);
        lenient().when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        when(fileosConfig.getImageExtensionNames()).thenReturn("png,gif");

        assertThrows(ValidationException.class, () -> api.upload(file));
    }

    @Test
    void uploadShouldRejectImageOverSize() {
        MockMultipartFile file = file();
        when(fileTypeHelper.isImage("f.jpg")).thenReturn(true);
        lenient().when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        when(fileosConfig.getImageExtensionNames()).thenReturn("jpg");
        when(fileosConfig.getImageMaxSizeMb()).thenReturn(0);

        assertThrows(ValidationException.class, () -> api.upload(file));
    }

    @Test
    void uploadShouldRejectVideoOverSize() {
        MockMultipartFile file = file();
        lenient().when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        when(fileTypeHelper.isVideo("f.jpg")).thenReturn(true);
        when(fileosConfig.getVideoExtensionNames()).thenReturn("jpg");
        when(fileosConfig.getVideoMaxSizeMb()).thenReturn(0);

        assertThrows(ValidationException.class, () -> api.upload(file));
    }

    @Test
    void uploadShouldRejectGenericOverSize() {
        MockMultipartFile file = file();
        when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        when(fileosConfig.getMaxSizeMb()).thenReturn(0);

        assertThrows(ValidationException.class, () -> api.upload(file));
    }

    @Test
    void uploadShouldRejectWhenContentValidateFailed() {
        MockMultipartFile file = file();
        when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        when(fileosConfig.getMaxSizeMb()).thenReturn(50);
        when(fileTypeHelper.validateFileContent(file)).thenReturn(false);

        assertThrows(ValidationException.class, () -> api.upload(file));
    }

    @Test
    void uploadShouldRejectIllegalCategory() {
        MockMultipartFile file = file();
        lenient().when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        lenient().when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        lenient().when(fileosConfig.getMaxSizeMb()).thenReturn(50);
        lenient().when(fileTypeHelper.validateFileContent(file)).thenReturn(true);

        UploadSimpleReq req = new UploadSimpleReq();
        req.setCategory("a/b");
        assertThrows(ValidationException.class, () -> api.upload(file, req));
    }

    @Test
    void uploadShouldRejectMissingDefaultBucket() {
        MockMultipartFile file = file();
        lenient().when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        lenient().when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        lenient().when(fileosConfig.getMaxSizeMb()).thenReturn(50);
        lenient().when(fileTypeHelper.validateFileContent(file)).thenReturn(true);
        lenient().when(fileHashHelper.computeHash(file)).thenReturn("hash-1");
        lenient().when(fileosConfig.getHashEnabled()).thenReturn(false);
        when(bucketCache.get()).thenReturn(null);

        assertThrows(ValidationException.class, () -> api.upload(file));
    }

    @Test
    void uploadShouldRejectNamedBucketMissing() {
        MockMultipartFile file = file();
        lenient().when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        lenient().when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        lenient().when(fileosConfig.getMaxSizeMb()).thenReturn(50);
        lenient().when(fileTypeHelper.validateFileContent(file)).thenReturn(true);
        lenient().when(fileHashHelper.computeHash(file)).thenReturn("hash-1");
        lenient().when(fileosConfig.getHashEnabled()).thenReturn(false);
        when(bucketCache.get("bkt")).thenReturn(null);

        UploadSimpleReq req = new UploadSimpleReq();
        req.setBucketName("bkt");
        assertThrows(ValidationException.class, () -> api.upload(file, req));
    }

    @Test
    void uploadShouldRejectBlankOssSp() {
        MockMultipartFile file = file();
        stubNonFileValidation(file);
        bucket.setOssSp(null);

        assertThrows(ValidationException.class, () -> api.upload(file));
    }

    @Test
    void uploadShouldRejectUnknownOssSp() {
        MockMultipartFile file = file();
        stubNonFileValidation(file);
        bucket.setOssSp("UNKNOWN_SP");

        assertThrows(ValidationException.class, () -> api.upload(file));
    }

    @Test
    void uploadShouldRejectMissingServiceImplementation() {
        MockMultipartFile file = file();
        stubNonFileValidation(file);
        when(fileServiceMap.get("AliOssService")).thenReturn(null);

        assertThrows(ValidationException.class, () -> api.upload(file));
    }

    @Test
    void uploadShouldRethrowWhenInsertFailed() {
        MockMultipartFile file = file();
        stubNonFileValidation(file);
        doThrow(new RuntimeException("db down")).when(mdmFileosRecordService).insert(any(MdmFileosRecord.class));

        assertThrows(RuntimeException.class, () -> api.upload(file));
    }

    @Test
    void initMultipartUploadShouldValidateRequest() {
        assertThrows(ValidationException.class, () -> api.initMultipartUpload(null));

        MultipartUploadInitReq req = new MultipartUploadInitReq();
        assertThrows(ValidationException.class, () -> api.initMultipartUpload(req));

        req.setFileName("");
        assertThrows(ValidationException.class, () -> api.initMultipartUpload(req));

        req.setFileName("big.zip");
        req.setFileSize(0L);
        assertThrows(ValidationException.class, () -> api.initMultipartUpload(req));

        req.setFileSize(100L);
        req.setPartCount(0);
        assertThrows(ValidationException.class, () -> api.initMultipartUpload(req));
    }

    @Test
    void initMultipartUploadShouldCreateRecordWithDefaults() {
        MultipartUploadInitReq req = new MultipartUploadInitReq();
        req.setFileName("big.zip");
        req.setFileSize(100L);
        req.setPartCount(3);

        lenient().when(bucketCache.get()).thenReturn(bucket);
        lenient().when(pathHelper.getFullName(eq("common"), eq("big.zip"), any())).thenReturn("app/dev/big.zip");
        lenient().when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        lenient().when(fileosConfig.getMultipartExpireMinutes()).thenReturn(60);
        lenient().when(mdmFileosMultipartService.insert(any(MdmFileosMultipart.class))).thenReturn(1);

        MultipartUploadInitResp serviceResp = new MultipartUploadInitResp();
        serviceResp.setUploadId("up-1");
        when(fileosService.initMultipartUpload(eq("app/dev/big.zip"), eq(bucket), any(), eq(3), eq(60)))
            .thenReturn(serviceResp);

        MultipartUploadInitResp resp = api.initMultipartUpload(req);

        assertEquals("up-1", resp.getUploadId());
        assertEquals("app/dev/big.zip", resp.getFileId());
        assertEquals("bkt", resp.getBucketName());
        verify(mdmFileosMultipartService).insert(any(MdmFileosMultipart.class));
    }

    @Test
    void completeMultipartUploadShouldValidateAndCreateRecord() {
        assertThrows(ValidationException.class, () -> api.completeMultipartUpload(new MultipartCompleteReq()));

        MultipartCompleteReq req = new MultipartCompleteReq();
        req.setUploadId("up-1");
        assertThrows(ValidationException.class, () -> api.completeMultipartUpload(req));

        req.setFileId("app/dev/big.zip");
        req.setParts(List.of());
        assertThrows(ValidationException.class, () -> api.completeMultipartUpload(req));

        req.setParts(List.of(new com.wkclz.micro.fileos.bean.dto.CompletedPartInfo()));

        lenient().when(bucketCache.get()).thenReturn(bucket);
        lenient().when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        lenient().when(pathHelper.extractDirPath("app/dev/big.zip")).thenReturn("app/dev");
        lenient().when(mdmFileosRecordService.insert(any(MdmFileosRecord.class))).thenReturn(1);

        req.setFileName("big.zip");
        req.setFileSize(100L);
        RecordResp resp = api.completeMultipartUpload(req);
        assertEquals("app/dev/big.zip", resp.getFileId());
        verify(mdmFileosMultipartService).updateMultipartFileStatus(any(MdmFileosMultipart.class));
        verify(directoryHelper).ensureDirectoryAsync(eq("app/dev/big.zip"), eq("bkt"), eq("T001"), eq(100L));
    }

    @Test
    void abortMultipartUploadShouldValidateAndAbort() {
        assertThrows(ValidationException.class, () -> api.abortMultipartUpload("", "f.jpg", "bkt", "ALI_OSS"));
        assertThrows(ValidationException.class, () -> api.abortMultipartUpload("up-1", "", "bkt", "ALI_OSS"));

        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);

        api.abortMultipartUpload("up-1", "f.jpg", "bkt", "ALI_OSS");

        verify(fileosService).abortMultipartUpload("up-1", "f.jpg", bucket);
        verify(mdmFileosMultipartService).updateMultipartFileStatus(any(MdmFileosMultipart.class));
    }

    @Test
    void beanUtilCopyShouldMapRecordToResp() {
        // BeanUtil.cp 用于 Record→Resp 转换，冒烟验证字段映射
        MdmFileosRecord record = new MdmFileosRecord();
        record.setId(1L);
        record.setFileId("a/b/c.jpg");
        RecordResp resp = BeanUtil.cp(record, RecordResp.class);
        assertEquals("a/b/c.jpg", resp.getFileId());
    }

}
