package com.wkclz.micro.fileos.api.impl;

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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

/**
 * 下载 API 实现（URL 解析 / 记录缺失 / 全量与范围下载）
 */
@ExtendWith(MockitoExtension.class)
class FileosDownloadApiImplTest {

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
    private FileosDownloadApiImpl api;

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

    private void stubFound(String recordFileId) {
        MdmFileosRecord record = new MdmFileosRecord();
        record.setFileId(recordFileId);
        record.setBucketName("bkt");
        when(mdmFileosRecordService.getRecordByFileId(recordFileId, "T001")).thenReturn(record);
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
    }

    @Test
    void downloadShouldReturnStreamForRecord() {
        stubFound("app/dev/f.jpg");
        InputStream stream = new ByteArrayInputStream("data".getBytes(StandardCharsets.UTF_8));
        when(fileosService.download("app/dev/f.jpg", bucket)).thenReturn(stream);

        assertEquals(stream, api.download("app/dev/f.jpg"));
    }

    @Test
    void downloadShouldExtractFileIdFromUrl() {
        stubFound("app/dev/f.jpg");
        InputStream stream = new ByteArrayInputStream("data".getBytes(StandardCharsets.UTF_8));
        when(fileosService.download("app/dev/f.jpg", bucket)).thenReturn(stream);

        assertEquals(stream, api.download("https://oss.example.com/app/dev/f.jpg?sig=1"));
    }

    @Test
    void downloadShouldReturnNullWhenRecordMissing() {
        when(mdmFileosRecordService.getRecordByFileId("missing.jpg", "T001")).thenReturn(null);
        assertNull(api.download("missing.jpg"));
    }

    @Test
    void rangeDownloadShouldDelegateWithOffset() {
        stubFound("app/dev/f.jpg");
        InputStream stream = new ByteArrayInputStream("range".getBytes(StandardCharsets.UTF_8));
        when(fileosService.download("app/dev/f.jpg", bucket, 10L, 100L)).thenReturn(stream);

        assertEquals(stream, api.download("app/dev/f.jpg", 10L, 100L));
    }

    @Test
    void rangeDownloadShouldReturnNullWhenRecordMissing() {
        when(mdmFileosRecordService.getRecordByFileId("missing.jpg", "T001")).thenReturn(null);
        assertNull(api.download("missing.jpg", 0L, 10L));
    }

    @Test
    void getFileIdShouldReturnOriginalWhenNotUrlOrNoPath() {
        // 通过 download 行为间接覆盖：非 http 直接返回，http 无 path 亦原样返回
        when(mdmFileosRecordService.getRecordByFileId("plain.jpg", "T001")).thenReturn(null);
        assertNull(api.download("plain.jpg"));

        when(mdmFileosRecordService.getRecordByFileId("http://hostonly", "T001")).thenReturn(null);
        assertNull(api.download("http://hostonly"));
    }

}
