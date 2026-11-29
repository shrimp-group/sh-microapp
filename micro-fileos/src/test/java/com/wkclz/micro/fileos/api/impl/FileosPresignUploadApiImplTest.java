package com.wkclz.micro.fileos.api.impl;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.fileos.bean.entity.MdmFileosBucket;
import com.wkclz.micro.fileos.bean.entity.MdmFileosMultipart;
import com.wkclz.micro.fileos.bean.entity.MdmFileosRecord;
import com.wkclz.micro.fileos.bean.req.MultipartCompleteReq;
import com.wkclz.micro.fileos.bean.req.MultipartUploadInitReq;
import com.wkclz.micro.fileos.bean.req.PresignCompleteReq;
import com.wkclz.micro.fileos.bean.req.PresignUploadReq;
import com.wkclz.micro.fileos.bean.resp.MultipartUploadInitResp;
import com.wkclz.micro.fileos.bean.resp.PresignUploadResp;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 预签名上传 API 实现（简单/分片预签名与完成确认）
 */
@ExtendWith(MockitoExtension.class)
class FileosPresignUploadApiImplTest {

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
    private MdmFileosMultipartService mdmFileosMultipartService;

    @Mock
    private FileosService fileosService;

    @InjectMocks
    private FileosPresignUploadApiImpl api;

    private final MdmFileosBucket bucket = new MdmFileosBucket();

    @BeforeEach
    void setUp() {
        IdentityContext.setTenantCode("T001");
        bucket.setBucketName("bkt");
        bucket.setOssSp("ALI_OSS");
    }

    @AfterEach
    void cleanIdentity() {
        IdentityContext.setTenantCode(null);
    }

    private void stubCommon() {
        lenient().when(bucketCache.get()).thenReturn(bucket);
        lenient().when(pathHelper.getFullName(any(), any(), any()))
            .thenReturn("app/dev/f.jpg");
        lenient().when(pathHelper.extractDirPath("app/dev/f.jpg")).thenReturn("app/dev");
        lenient().when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        lenient().when(mdmFileosRecordService.insert(any(MdmFileosRecord.class))).thenReturn(1);
    }

    private PresignUploadReq presignReq() {
        PresignUploadReq req = new PresignUploadReq();
        req.setFileName("f.jpg");
        req.setFileSize(100L);
        return req;
    }

    @Test
    void presignUploadShouldValidateRequest() {
        assertThrows(ValidationException.class, () -> api.presignUpload(null));

        PresignUploadReq req = new PresignUploadReq();
        assertThrows(ValidationException.class, () -> api.presignUpload(req));

        req.setFileName("f.jpg");
        req.setFileSize(0L);
        assertThrows(ValidationException.class, () -> api.presignUpload(req));
    }

    @Test
    void presignUploadShouldRejectOversizeImage() {
        when(fileTypeHelper.isImage("f.jpg")).thenReturn(true);
        lenient().when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        when(fileosConfig.getImageMaxSizeMb()).thenReturn(0);

        assertThrows(ValidationException.class, () -> api.presignUpload(presignReq()));
    }

    @Test
    void presignUploadShouldRejectOversizeVideo() {
        lenient().when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        when(fileTypeHelper.isVideo("f.jpg")).thenReturn(true);
        when(fileosConfig.getVideoMaxSizeMb()).thenReturn(0);

        assertThrows(ValidationException.class, () -> api.presignUpload(presignReq()));
    }

    @Test
    void presignUploadShouldRejectOversizeGeneric() {
        when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        when(fileosConfig.getMaxSizeMb()).thenReturn(0);

        assertThrows(ValidationException.class, () -> api.presignUpload(presignReq()));
    }

    @Test
    void presignUploadShouldAcceptValidVideoFile() {
        PresignUploadReq req = presignReq();
        req.setFileName("v.mp4");
        stubCommon();
        lenient().when(fileTypeHelper.isImage("v.mp4")).thenReturn(false);
        when(fileTypeHelper.isVideo("v.mp4")).thenReturn(true);
        when(fileosConfig.getVideoMaxSizeMb()).thenReturn(50);
        when(fileosConfig.getPresignExpireMinutes()).thenReturn(30);

        PresignUploadResp serviceResp = new PresignUploadResp();
        when(fileosService.presignUpload(eq("app/dev/f.jpg"), eq(bucket), any(), eq(30))).thenReturn(serviceResp);

        PresignUploadResp resp = api.presignUpload(req);
        assertEquals("app/dev/f.jpg", resp.getFileId());
    }

    @Test
    void presignUploadShouldCreateUploadingRecord() {
        PresignUploadReq req = presignReq();
        stubCommon();
        when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        when(fileosConfig.getMaxSizeMb()).thenReturn(50);
        when(fileosConfig.getPresignExpireMinutes()).thenReturn(30);

        PresignUploadResp serviceResp = new PresignUploadResp();
        serviceResp.setPresignUrl("https://presign/f.jpg");
        when(fileosService.presignUpload(eq("app/dev/f.jpg"), eq(bucket), any(), eq(30))).thenReturn(serviceResp);

        PresignUploadResp resp = api.presignUpload(req);

        assertEquals("app/dev/f.jpg", resp.getFileId());
        assertEquals("bkt", resp.getBucketName());
        assertEquals(30, resp.getExpireMinutes());
        assertEquals("https://presign/f.jpg", resp.getPresignUrl());
        verify(mdmFileosRecordService).insert(any(MdmFileosRecord.class));
    }

    @Test
    void presignUploadShouldUseRequestContentTypeAndExpire() {
        PresignUploadReq req = presignReq();
        req.setContentType("image/jpeg");
        req.setExpireMinutes(15);
        stubCommon();
        when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        when(fileosConfig.getMaxSizeMb()).thenReturn(50);

        PresignUploadResp serviceResp = new PresignUploadResp();
        when(fileosService.presignUpload(eq("app/dev/f.jpg"), eq(bucket), eq("image/jpeg"), eq(15)))
            .thenReturn(serviceResp);

        PresignUploadResp resp = api.presignUpload(req);
        assertEquals(15, resp.getExpireMinutes());
    }

    @Test
    void presignUploadBatchShouldRejectEmptyList() {
        assertThrows(ValidationException.class, () -> api.presignUploadBatch(List.of()));
        assertThrows(ValidationException.class, () -> api.presignUploadBatch(null));
    }

    @Test
    void presignUploadBatchShouldLoopRequests() {
        PresignUploadReq req = presignReq();
        stubCommon();
        when(fileTypeHelper.isImage("f.jpg")).thenReturn(false);
        when(fileTypeHelper.isVideo("f.jpg")).thenReturn(false);
        when(fileosConfig.getMaxSizeMb()).thenReturn(50);
        when(fileosConfig.getPresignExpireMinutes()).thenReturn(30);
        when(fileosService.presignUpload(eq("app/dev/f.jpg"), eq(bucket), any(), eq(30)))
            .thenReturn(new PresignUploadResp());

        List<PresignUploadResp> responses = api.presignUploadBatch(List.of(req, req));
        assertEquals(2, responses.size());
    }

    @Test
    void initMultipartUploadShouldValidateRequest() {
        assertThrows(ValidationException.class, () -> api.initMultipartUpload(null));

        MultipartUploadInitReq req = new MultipartUploadInitReq();
        assertThrows(ValidationException.class, () -> api.initMultipartUpload(req));

        req.setFileName("big.zip");
        assertThrows(ValidationException.class, () -> api.initMultipartUpload(req));
    }

    @Test
    void initMultipartUploadShouldRejectMissingPartCount() {
        MultipartUploadInitReq req = new MultipartUploadInitReq();
        req.setFileName("big.zip");
        req.setFileSize(100L);
        lenient().when(bucketCache.get()).thenReturn(bucket);
        lenient().when(pathHelper.getFullName(eq("common"), eq("big.zip"), any()))
            .thenReturn("app/dev/big.zip");
        lenient().when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        lenient().when(fileosConfig.getMultipartExpireMinutes()).thenReturn(60);

        assertThrows(ValidationException.class, () -> api.initMultipartUpload(req));
    }

    @Test
    void initMultipartUploadShouldCreateMultipartRecord() {
        MultipartUploadInitReq req = new MultipartUploadInitReq();
        req.setFileName("big.zip");
        req.setFileSize(100L);
        req.setPartCount(3);

        stubCommon();
        when(fileosConfig.getMultipartExpireMinutes()).thenReturn(60);
        lenient().when(mdmFileosMultipartService.insert(any(MdmFileosMultipart.class))).thenReturn(1);

        MultipartUploadInitResp serviceResp = new MultipartUploadInitResp();
        serviceResp.setUploadId("up-1");
        when(fileosService.initMultipartUpload(eq("app/dev/f.jpg"), eq(bucket), any(), eq(3), eq(60)))
            .thenReturn(serviceResp);

        // 与 presign 上传共用路径 "app/dev/f.jpg"（fileName 改写为 f.jpg 便于复用 stub）
        req.setFileName("f.jpg");

        MultipartUploadInitResp resp = api.initMultipartUpload(req);

        assertEquals("up-1", resp.getUploadId());
        verify(mdmFileosMultipartService).insert(any(MdmFileosMultipart.class));
    }

    @Test
    void completeMultipartUploadShouldValidateAndComplete() {
        assertThrows(ValidationException.class, () -> api.completeMultipartUpload(new MultipartCompleteReq()));

        MultipartCompleteReq req = new MultipartCompleteReq();
        req.setUploadId("up-1");
        assertThrows(ValidationException.class, () -> api.completeMultipartUpload(req));

        req.setFileId("app/dev/f.jpg");
        req.setParts(List.of());
        assertThrows(ValidationException.class, () -> api.completeMultipartUpload(req));

        req.setParts(List.of(new com.wkclz.micro.fileos.bean.dto.CompletedPartInfo()));
        stubCommon();
        lenient().when(mdmFileosMultipartService.updateMultipartFileStatus(any(MdmFileosMultipart.class))).thenReturn(1);

        req.setFileName("f.jpg");
        req.setFileSize(100L);
        RecordResp resp = api.completeMultipartUpload(req);

        assertEquals("app/dev/f.jpg", resp.getFileId());
        verify(fileosService).completeMultipartUpload(eq("up-1"), eq("app/dev/f.jpg"), eq(bucket), anyList());
        verify(directoryHelper).ensureDirectoryAsync(eq("app/dev/f.jpg"), eq("bkt"), eq("T001"), eq(100L));
    }

    @Test
    void abortMultipartUploadShouldValidateAndAbort() {
        assertThrows(ValidationException.class, () -> api.abortMultipartUpload("", "f.jpg", "bkt", "ALI_OSS"));
        assertThrows(ValidationException.class, () -> api.abortMultipartUpload("up-1", "", "bkt", "ALI_OSS"));

        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        lenient().when(mdmFileosMultipartService.updateMultipartFileStatus(any(MdmFileosMultipart.class))).thenReturn(1);

        api.abortMultipartUpload("up-1", "f.jpg", "bkt", "ALI_OSS");

        verify(fileosService).abortMultipartUpload("up-1", "f.jpg", bucket);
    }

    @Test
    void presignCompleteShouldValidateAndComplete() {
        assertThrows(ValidationException.class,
            () -> api.presignComplete(completeReq(null, "f.jpg")));
        assertThrows(ValidationException.class,
            () -> api.presignComplete(completeReq("app/dev/f.jpg", "")));
    }

    @Test
    void presignCompleteShouldRejectMissingRecord() {
        when(mdmFileosRecordService.getRecordByFileId("app/dev/f.jpg", "T001")).thenReturn(null);
        assertThrows(ValidationException.class,
            () -> api.presignComplete(completeReq("app/dev/f.jpg", "f.jpg")));
    }

    @Test
    void presignCompleteShouldUpdateRecord() {
        MdmFileosRecord existing = new MdmFileosRecord();
        existing.setId(7L);
        existing.setFileId("app/dev/f.jpg");
        existing.setBucketName("bkt");
        existing.setFileSize(50L);
        when(mdmFileosRecordService.getRecordByFileId("app/dev/f.jpg", "T001")).thenReturn(existing);
        when(mdmFileosRecordService.updateByIdSelective(existing)).thenReturn(1);

        PresignCompleteReq req = completeReq("app/dev/f.jpg", "f.jpg");
        req.setFileSize(200L);
        req.setImageProcess("{\"resize\":{\"width\":100}}");

        RecordResp resp = api.presignComplete(req);

        assertEquals(Long.valueOf(7L), resp.getId());
        assertEquals(Long.valueOf(200L), existing.getFileSize());
        assertEquals("COMPLETED", existing.getUploadStatus());
        verify(directoryHelper).ensureDirectoryAsync(eq("app/dev/f.jpg"), eq("bkt"), eq("T001"), eq(200L));
    }

    @Test
    void presignCompleteShouldKeepOriginalSizeWhenNull() {
        MdmFileosRecord existing = new MdmFileosRecord();
        existing.setId(7L);
        existing.setFileId("app/dev/f.jpg");
        existing.setBucketName("bkt");
        existing.setFileSize(50L);
        when(mdmFileosRecordService.getRecordByFileId("app/dev/f.jpg", "T001")).thenReturn(existing);
        when(mdmFileosRecordService.updateByIdSelective(existing)).thenReturn(1);

        RecordResp resp = api.presignComplete(completeReq("app/dev/f.jpg", "f.jpg"));

        assertEquals(Long.valueOf(7L), resp.getId());
        assertEquals(Long.valueOf(50L), existing.getFileSize());
        verify(directoryHelper).ensureDirectoryAsync(eq("app/dev/f.jpg"), eq("bkt"), eq("T001"), eq(50L));
    }

    @Test
    void presignCompleteBatchShouldRejectEmptyAndLoop() {
        assertThrows(ValidationException.class, () -> api.presignCompleteBatch(List.of()));
        assertThrows(ValidationException.class, () -> api.presignCompleteBatch(null));

        MdmFileosRecord existing = new MdmFileosRecord();
        existing.setId(7L);
        existing.setFileId("app/dev/f.jpg");
        existing.setBucketName("bkt");
        when(mdmFileosRecordService.getRecordByFileId("app/dev/f.jpg", "T001")).thenReturn(existing);
        when(mdmFileosRecordService.updateByIdSelective(existing)).thenReturn(1);

        List<RecordResp> responses = api.presignCompleteBatch(List.of(completeReq("app/dev/f.jpg", "f.jpg")));
        assertEquals(1, responses.size());
    }

    @Test
    void presignCompleteShouldThrowWhenUpdateFailed() {
        MdmFileosRecord existing = new MdmFileosRecord();
        existing.setId(7L);
        existing.setFileId("app/dev/f.jpg");
        existing.setBucketName("bkt");
        when(mdmFileosRecordService.getRecordByFileId("app/dev/f.jpg", "T001")).thenReturn(existing);
        doThrow(new RuntimeException("db down")).when(mdmFileosRecordService).updateByIdSelective(existing);

        assertThrows(RuntimeException.class, () -> api.presignComplete(completeReq("app/dev/f.jpg", "f.jpg")));
    }

    private PresignCompleteReq completeReq(String fileId, String fileName) {
        PresignCompleteReq req = new PresignCompleteReq();
        req.setFileId(fileId);
        req.setFileName(fileName);
        return req;
    }

}
