package com.wkclz.micro.fileos.job;

import com.wkclz.micro.fileos.bean.entity.MdmFileosBucket;
import com.wkclz.micro.fileos.bean.entity.MdmFileosMultipart;
import com.wkclz.micro.fileos.bean.entity.MdmFileosRecord;
import com.wkclz.micro.fileos.config.FileosConfig;
import com.wkclz.micro.fileos.helper.BucketCache;
import com.wkclz.micro.fileos.job.impl.MultipartCleanupJob;
import com.wkclz.micro.fileos.service.FileosService;
import com.wkclz.micro.fileos.service.MdmFileosMultipartService;
import com.wkclz.micro.fileos.service.MdmFileosRecordService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 分片上传过期清理任务测试（分桶/服务商路由/失败计数）
 */
@ExtendWith(MockitoExtension.class)
class MultipartCleanupJobTest {

    @Mock
    private MdmFileosMultipartService mdmFileosMultipartService;

    @Mock
    private Map<String, FileosService> fileServiceMap;

    @Mock
    private BucketCache bucketCache;

    @Mock
    private FileosConfig fileosConfig;

    @Mock
    private MdmFileosRecordService mdmFileosRecordService;

    @Mock
    private FileosService fileosService;

    @InjectMocks
    private MultipartCleanupJob job;

    private MdmFileosMultipart multipart(String bucketName, String uploadId, String fileId) {
        MdmFileosMultipart multipart = new MdmFileosMultipart();
        multipart.setBucketName(bucketName);
        multipart.setUploadId(uploadId);
        multipart.setFileId(fileId);
        return multipart;
    }

    private MdmFileosBucket bucket(String ossSp) {
        MdmFileosBucket bucket = new MdmFileosBucket();
        bucket.setBucketName("bkt");
        bucket.setOssSp(ossSp);
        return bucket;
    }

    @BeforeEach
    void setUp() {
        lenient().when(fileosConfig.getMultipartMaxAgeHours()).thenReturn(null);
    }

    @Test
    void cleanupShouldReturnEarlyWhenNoExpiredRecords() {
        when(mdmFileosMultipartService.getExpiredMultipartList()).thenReturn(List.of());
        job.cleanup();
        verify(bucketCache, never()).get(any());
    }

    @Test
    void cleanupShouldAbortExpiredAndMarkRecords() {
        when(mdmFileosMultipartService.getExpiredMultipartList())
            .thenReturn(List.of(multipart("bkt", "up-1", "f.jpg")));
        when(bucketCache.get("bkt")).thenReturn(bucket("ALI_OSS"));
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(mdmFileosRecordService.selectByEntity(any(MdmFileosRecord.class)))
            .thenReturn(List.of(recordUploading()));

        job.cleanup();

        verify(fileosService).abortMultipartUpload(org.mockito.ArgumentMatchers.eq("up-1"),
            org.mockito.ArgumentMatchers.eq("f.jpg"), any(MdmFileosBucket.class));
        verify(mdmFileosMultipartService).updateByIdSelective(any(MdmFileosMultipart.class));
        verify(mdmFileosRecordService).updateByIdSelective(any(MdmFileosRecord.class));
    }

    @Test
    void cleanupShouldSkipAbortWhenBucketMissing() {
        when(mdmFileosMultipartService.getExpiredMultipartList())
            .thenReturn(List.of(multipart("missing", "up-1", "f.jpg")));
        when(bucketCache.get("missing")).thenReturn(null);

        job.cleanup();

        verify(fileosService, never()).abortMultipartUpload(any(), any(), any());
        verify(mdmFileosMultipartService).updateByIdSelective(any(MdmFileosMultipart.class));
    }

    @Test
    void cleanupShouldSkipAbortWhenOssSpBlank() {
        when(mdmFileosMultipartService.getExpiredMultipartList())
            .thenReturn(List.of(multipart("bkt", "up-1", "f.jpg")));
        when(bucketCache.get("bkt")).thenReturn(bucket(null));

        job.cleanup();

        verify(fileosService, never()).abortMultipartUpload(any(), any(), any());
    }

    @Test
    void cleanupShouldSkipAbortWhenOssSpUnknown() {
        when(mdmFileosMultipartService.getExpiredMultipartList())
            .thenReturn(List.of(multipart("bkt", "up-1", "f.jpg")));
        when(bucketCache.get("bkt")).thenReturn(bucket("UNKNOWN"));

        job.cleanup();

        verify(fileosService, never()).abortMultipartUpload(any(), any(), any());
        verify(mdmFileosMultipartService).updateByIdSelective(any(MdmFileosMultipart.class));
    }

    @Test
    void cleanupShouldCountFailedWhenAbortThrows() {
        when(mdmFileosMultipartService.getExpiredMultipartList())
            .thenReturn(List.of(multipart("bkt", "up-1", "f.jpg")));
        when(bucketCache.get("bkt")).thenReturn(bucket("ALI_OSS"));
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        doThrow(new RuntimeException("oss down")).when(fileosService)
            .abortMultipartUpload(any(), any(), any());

        job.cleanup();

        verify(mdmFileosMultipartService, never()).updateByIdSelective(any(MdmFileosMultipart.class));
        verify(mdmFileosRecordService, never()).updateByIdSelective(any(MdmFileosRecord.class));
    }

    private MdmFileosRecord recordUploading() {
        MdmFileosRecord record = new MdmFileosRecord();
        record.setUploadId("up-1");
        record.setUploadStatus("UPLOADING");
        return record;
    }

}
