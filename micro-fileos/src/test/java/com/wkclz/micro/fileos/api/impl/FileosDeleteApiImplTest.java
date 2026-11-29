package com.wkclz.micro.fileos.api.impl;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.fileos.bean.entity.MdmFileosBucket;
import com.wkclz.micro.fileos.bean.entity.MdmFileosRecord;
import com.wkclz.micro.fileos.config.FileosConfig;
import com.wkclz.micro.fileos.helper.BucketCache;
import com.wkclz.micro.fileos.helper.DirectoryHelper;
import com.wkclz.micro.fileos.helper.FileHashHelper;
import com.wkclz.micro.fileos.helper.FileTypeHelper;
import com.wkclz.micro.fileos.helper.PathHelper;
import com.wkclz.micro.fileos.service.FileosService;
import com.wkclz.micro.fileos.service.MdmFileosRecordService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 删除 API 实现（租户校验/分服务商分桶删除/目录统计回退）
 */
@ExtendWith(MockitoExtension.class)
class FileosDeleteApiImplTest {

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

    @InjectMocks
    private FileosDeleteApiImpl api;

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

    private MdmFileosRecord record(Long id, String fileId, String tenantCode, String ossSp, String bucketName,
                                   String dirPath, Long fileSize) {
        MdmFileosRecord record = new MdmFileosRecord();
        record.setId(id);
        record.setFileId(fileId);
        record.setTenantCode(tenantCode);
        record.setOssSp(ossSp);
        record.setBucketName(bucketName);
        record.setDirPath(dirPath);
        record.setFileSize(fileSize);
        return record;
    }

    @Test
    void deleteSingleShouldReturnZeroWhenRecordMissing() {
        when(mdmFileosRecordService.getRecordByFileId("missing.jpg", null)).thenReturn(null);
        assertEquals(0, api.delete("missing.jpg"));
    }

    @Test
    void deleteSingleShouldRejectOtherTenant() {
        when(mdmFileosRecordService.getRecordByFileId("f.jpg", null))
            .thenReturn(record(1L, "f.jpg", "T999", "ALI_OSS", "bkt", null, null));

        assertThrows(ValidationException.class, () -> api.delete("f.jpg"));
    }

    @Test
    void deleteSingleShouldDelegateToBatch() {
        when(mdmFileosRecordService.getRecordByFileId("f.jpg", null))
            .thenReturn(record(1L, "f.jpg", "T001", "ALI_OSS", "bkt", null, null));
        when(mdmFileosRecordService.getRecordByFileIds(List.of("f.jpg"), null))
            .thenReturn(List.of(record(1L, "f.jpg", "T001", "ALI_OSS", "bkt", null, null)));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);

        assertEquals(1, api.delete("f.jpg"));

        verify(fileosService).delete(List.of("f.jpg"), bucket);
        ArgumentCaptor<com.wkclz.micro.fileos.bean.entity.MdmFileosRecord> idsCaptor =
            ArgumentCaptor.forClass(com.wkclz.micro.fileos.bean.entity.MdmFileosRecord.class);
        verify(mdmFileosRecordService).deleteByIds(idsCaptor.capture());
        assertEquals(List.of(1L), idsCaptor.getValue().getIds());
    }

    @Test
    void deleteBatchShouldReturnZeroWhenNoRecords() {
        when(mdmFileosRecordService.getRecordByFileIds(List.of("missing.jpg"), null)).thenReturn(List.of());
        assertEquals(0, api.delete(List.of("missing.jpg")));
    }

    @Test
    void deleteBatchShouldRejectOtherTenantRecords() {
        when(mdmFileosRecordService.getRecordByFileIds(List.of("f.jpg"), null))
            .thenReturn(List.of(record(1L, "f.jpg", "T999", "ALI_OSS", "bkt", null, null)));

        assertThrows(ValidationException.class, () -> api.delete(List.of("f.jpg")));
        verify(mdmFileosRecordService, never()).deleteByIds(any(com.wkclz.micro.fileos.bean.entity.MdmFileosRecord.class));
    }

    @Test
    void deleteBatchShouldGroupByOssSpAndBucket() {
        MdmFileosRecord ali = record(1L, "a.jpg", "T001", "ALI_OSS", "bkt", "app", 100L);
        MdmFileosRecord s3 = record(2L, "b.jpg", "T001", "AWS_S3", "bkt2", "app", 200L);
        when(mdmFileosRecordService.getRecordByFileIds(List.of("a.jpg", "b.jpg"), null))
            .thenReturn(List.of(ali, s3));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        MdmFileosBucket bucket2 = new MdmFileosBucket();
        bucket2.setBucketName("bkt2");
        bucket2.setOssSp("AWS_S3");
        when(bucketCache.get("bkt2")).thenReturn(bucket2);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileServiceMap.get("S3Service")).thenReturn(fileosService);

        assertEquals(2, api.delete(List.of("a.jpg", "b.jpg")));

        verify(fileosService).delete(List.of("a.jpg"), bucket);
        verify(fileosService).delete(List.of("b.jpg"), bucket2);
        ArgumentCaptor<com.wkclz.micro.fileos.bean.entity.MdmFileosRecord> idsCaptor =
            ArgumentCaptor.forClass(com.wkclz.micro.fileos.bean.entity.MdmFileosRecord.class);
        verify(mdmFileosRecordService).deleteByIds(idsCaptor.capture());
        assertEquals(List.of(1L, 2L), idsCaptor.getValue().getIds());
        verify(directoryHelper).updateDirectoryStatsOnDelete("app", "bkt", "T001", 100L);
        verify(directoryHelper).updateDirectoryStatsOnDelete("app", "bkt2", "T001", 200L);
    }

    @Test
    void deleteBatchShouldSkipDirectoryStatsWhenMissingFields() {
        MdmFileosRecord noDir = record(1L, "a.jpg", "T001", "ALI_OSS", "bkt", null, 100L);
        MdmFileosRecord noSize = record(2L, "b.jpg", "T001", "ALI_OSS", "bkt", "app", null);
        when(mdmFileosRecordService.getRecordByFileIds(List.of("a.jpg", "b.jpg"), null))
            .thenReturn(List.of(noDir, noSize));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);

        assertEquals(2, api.delete(List.of("a.jpg", "b.jpg")));

        verify(directoryHelper, never()).updateDirectoryStatsOnDelete(any(), any(), any(), any(long.class));
    }

    @Test
    void deleteBatchShouldWarnWhenSomeRecordsMissing() {
        // 请求 2 条，实际只找到 1 条 → 覆盖 warn 分支
        when(mdmFileosRecordService.getRecordByFileIds(List.of("a.jpg", "gone.jpg"), null))
            .thenReturn(List.of(record(1L, "a.jpg", "T001", "ALI_OSS", "bkt", null, null)));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);

        assertEquals(1, api.delete(List.of("a.jpg", "gone.jpg")));
    }

}
