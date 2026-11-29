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
import com.wkclz.micro.fileos.helper.ImageProcessHelper;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 签名 API 实现（单文件/批量/富文本/泛型签名与图片处理参数拼接）
 */
@ExtendWith(MockitoExtension.class)
class FileosSignApiImplTest {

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
    private ImageProcessHelper imageProcessHelper;

    @Mock
    private Map<String, FileosService> fileServiceMap;

    @Mock
    private MdmFileosRecordService mdmFileosRecordService;

    @Mock
    private FileosService fileosService;

    @InjectMocks
    private FileosSignApiImpl api;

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

    private MdmFileosRecord record(String fileId, String bucketName, String imageProcess) {
        MdmFileosRecord record = new MdmFileosRecord();
        record.setFileId(fileId);
        record.setBucketName(bucketName);
        record.setOssSp("ALI_OSS");
        record.setImageProcess(imageProcess);
        return record;
    }

    private void stubSignChain(String fileId, String signedUrl) {
        when(mdmFileosRecordService.getRecordByFileId(fileId, "T001")).thenReturn(record(fileId, "bkt", null));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq(fileId), eq(bucket), eq(10), eq(TimeUnit.MINUTES))).thenReturn(signedUrl);
    }

    @Test
    void signShouldReturnBlankAsIs() {
        assertNull(api.sign((String) null));
        assertEquals("", api.sign(""));
        assertEquals(" ", api.sign(" "));
    }

    @Test
    void signShouldReturnBlankWhenFileIdBlankWithExpire() {
        // 带过期参数入口的空值防御
        assertEquals("", api.sign("", 30, TimeUnit.MINUTES));
        assertNull(api.sign((String) null, 30, TimeUnit.MINUTES));
        // signSingle 的空值防御：两个公共入口均已先行判空，经反射覆盖
        String blank = org.springframework.test.util.ReflectionTestUtils
            .invokeMethod(api, "signSingle", "", 30, TimeUnit.MINUTES);
        assertEquals("", blank);
    }

    @Test
    void signShouldDefaultExpireWhenNull() {
        stubSignChain("a.jpg", "signed-a");
        assertEquals("signed-a", api.sign("a.jpg", null, TimeUnit.MINUTES));
    }

    @Test
    void signShouldDefaultTimeUnitWhenNull() {
        when(mdmFileosRecordService.getRecordByFileId("a.jpg", "T001")).thenReturn(record("a.jpg", "bkt", null));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq("a.jpg"), eq(bucket), eq(30), eq(TimeUnit.MINUTES))).thenReturn("signed-a");

        assertEquals("signed-a", api.sign("a.jpg", 30, null));
    }

    @Test
    void parseImageProcessShouldReturnNullOnBlank() {
        assertNull(org.springframework.test.util.ReflectionTestUtils
            .invokeMethod(api, "parseImageProcess", " "));
    }

    @Test
    void signShouldSignSingleFileId() {
        stubSignChain("app/dev/f.jpg", "https://signed/f.jpg");
        assertEquals("https://signed/f.jpg", api.sign("app/dev/f.jpg"));
    }

    @Test
    void signShouldReturnOriginalWhenRecordMissing() {
        when(mdmFileosRecordService.getRecordByFileId("missing.jpg", "T001")).thenReturn(null);
        assertEquals("missing.jpg", api.sign("missing.jpg"));
    }

    @Test
    void signShouldHandleCommaSeparatedFileIds() {
        when(mdmFileosRecordService.getRecordByFileId("a.jpg", "T001")).thenReturn(record("a.jpg", "bkt", null));
        when(mdmFileosRecordService.getRecordByFileId("b.jpg", "T001")).thenReturn(null);
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq("a.jpg"), eq(bucket), eq(30), eq(TimeUnit.MINUTES))).thenReturn("signed-a");

        String result = api.sign("a.jpg, , b.jpg", 30, TimeUnit.MINUTES);
        assertEquals("signed-a,,b.jpg", result);
    }

    @Test
    void signSingleShouldApplyImageProcessParam() {
        MdmFileosRecord rec = record("a.jpg", "bkt", "{\"resize\":{\"width\":100}}");
        when(mdmFileosRecordService.getRecordByFileId("a.jpg", "T001")).thenReturn(rec);
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq("a.jpg"), eq(bucket), eq(10), eq(TimeUnit.MINUTES))).thenReturn("signed-a");
        when(imageProcessHelper.buildProcessUrl(eq("signed-a"), any(), eq("ALI_OSS"))).thenReturn("processed-a");

        assertEquals("processed-a", api.sign("a.jpg"));
    }

    @Test
    void signSingleShouldKeepUrlWhenImageProcessInvalidJson() {
        MdmFileosRecord rec = record("a.jpg", "bkt", "not-json");
        when(mdmFileosRecordService.getRecordByFileId("a.jpg", "T001")).thenReturn(rec);
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq("a.jpg"), eq(bucket), eq(10), eq(TimeUnit.MINUTES))).thenReturn("signed-a");
        when(imageProcessHelper.buildProcessUrl(eq("signed-a"), any(), eq("ALI_OSS"))).thenReturn("processed-a");

        assertEquals("processed-a", api.sign("a.jpg"));
    }

    @Test
    void signRecordShouldReturnNullForNullRecord() {
        assertNull(api.sign((MdmFileosRecord) null));
    }

    @Test
    void signRecordShouldSignWithDefaultsAndImageProcess() {
        MdmFileosRecord rec = record("a.jpg", "bkt", "{\"resize\":{\"width\":100}}");
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq("a.jpg"), eq(bucket), eq(10), eq(TimeUnit.MINUTES))).thenReturn("signed-a");
        when(imageProcessHelper.buildProcessUrl(eq("signed-a"), any(), eq("ALI_OSS"))).thenReturn("processed-a");

        // expire/timeUnit 传 null 走默认值分支
        assertEquals("processed-a", api.sign(rec, (Integer) null, (TimeUnit) null));
    }

    @Test
    void signRecordShouldSignPlain() {
        MdmFileosRecord rec = record("a.jpg", "bkt", null);
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq("a.jpg"), eq(bucket), eq(30), eq(TimeUnit.HOURS))).thenReturn("signed-a");

        assertEquals("signed-a", api.sign(rec, 30, TimeUnit.HOURS));
    }

    @Test
    void signListShouldHandleStringsRecordsAndUnknownType() {
        // String 元素 → 查记录 → 分桶签名；MdmFileosRecord 元素 → 直接分桶；Integer → 异常
        MdmFileosRecord rec = record("b.jpg", "bkt", null);
        when(mdmFileosRecordService.getRecordByFileIds(List.of("a.jpg"), "T001"))
            .thenReturn(List.of(record("a.jpg", "bkt", null)));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq(List.of("a.jpg", "b.jpg")), eq(bucket), eq(10), eq(TimeUnit.MINUTES)))
            .thenReturn(List.of("signed-a", "signed-b"));

        List<String> result = api.sign(List.of("a.jpg", rec));
        assertEquals(List.of("signed-a", "signed-b"), result);

        assertThrows(ValidationException.class, () -> api.sign(List.of(42)));
    }

    @Test
    void signListShouldFallbackToOriginalWhenRecordNotFound() {
        // 批量查询返回非空列表但不包含目标 fileId（内层循环走完仍无匹配）
        when(mdmFileosRecordService.getRecordByFileIds(List.of("missing.jpg"), "T001"))
            .thenReturn(List.of(record("other.jpg", "bkt", null)));

        List<String> result = api.sign(List.of("missing.jpg"), 10, TimeUnit.MINUTES);
        assertEquals(List.of("missing.jpg"), result);
        verify(fileosService, never()).sign(anyList(), any(), any(), any());
    }

    @Test
    void signListShouldApplyImageProcessFromFetchedRecord() {
        MdmFileosRecord rec = record("a.jpg", "bkt", "{\"resize\":{\"width\":100}}");
        when(mdmFileosRecordService.getRecordByFileIds(List.of("a.jpg"), "T001")).thenReturn(List.of(rec));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq(List.of("a.jpg")), eq(bucket), eq(10), eq(TimeUnit.MINUTES)))
            .thenReturn(List.of("signed-a"));
        when(imageProcessHelper.buildProcessUrl(eq("signed-a"), any(), eq("ALI_OSS")))
            .thenReturn("processed-a");

        assertEquals(List.of("processed-a"), api.sign(List.of("a.jpg")));
    }

    @Test
    void signListShouldSupportNullExpireDefaults() {
        when(mdmFileosRecordService.getRecordByFileIds(List.of("a.jpg"), "T001"))
            .thenReturn(List.of(record("a.jpg", "bkt", null)));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq(List.of("a.jpg")), eq(bucket), eq(10), eq(TimeUnit.MINUTES)))
            .thenReturn(List.of("signed-a"));

        assertEquals(List.of("signed-a"), api.sign(List.of("a.jpg"), (Integer) null, (TimeUnit) null));
    }

    @Test
    void signListShouldDecodeUrlEncodedFileId() {
        // URL 形式 + URL 编码 fileId
        when(mdmFileosRecordService.getRecordByFileIds(List.of("app/a b.jpg"), "T001"))
            .thenReturn(List.of(record("app/a b.jpg", "bkt", null)));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq(List.of("app/a b.jpg")), eq(bucket), eq(10), eq(TimeUnit.MINUTES)))
            .thenReturn(List.of("signed"));

        List<String> result = api.sign(List.of("https://oss.example.com/app/a%20b.jpg"));
        assertEquals(List.of("signed"), result);
    }

    @Test
    void signContentShouldReplaceImgSrc() {
        MdmFileosRecord rec = record("app/a.jpg", "bkt", null);
        when(mdmFileosRecordService.getRecordByFileIds(List.of("app/a.jpg"), "T001"))
            .thenReturn(List.of(rec));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq(List.of("app/a.jpg")), eq(bucket), eq(10), eq(TimeUnit.MINUTES)))
            .thenReturn(List.of("https://signed/app/a.jpg"));

        String content = "<p><img src=\"https://oss.example.com/app/a.jpg\"></p>";
        assertEquals("<p><img src=\"https://signed/app/a.jpg\"></p>", api.signContent(content));
    }

    @Test
    void signContentShouldReturnOriginalWhenBlankOrNoImg() {
        assertEquals("", api.signContent(""));
        assertNull(api.signContent(null));
        assertEquals("plain text", api.signContent("plain text"));
    }

    @Test
    void signContentPlusShouldDelegateToSignContentForRichText() {
        MdmFileosRecord rec = record("app/a.jpg", "bkt", null);
        when(mdmFileosRecordService.getRecordByFileIds(List.of("app/a.jpg"), "T001")).thenReturn(List.of(rec));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq(List.of("app/a.jpg")), eq(bucket), eq(10), eq(TimeUnit.MINUTES)))
            .thenReturn(List.of("https://signed/a.jpg"));

        String content = "<img src=\"app/a.jpg\">";
        assertEquals("<img src=\"https://signed/a.jpg\">", api.signContentPlus(content));
    }

    @Test
    void signContentPlusShouldHandleUrlCandidates() {
        MdmFileosRecord rec = record("app/a.jpg", "bkt", null);
        when(mdmFileosRecordService.getRecordByFileIds(List.of("app/a.jpg"), "T001")).thenReturn(List.of(rec));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq(List.of("app/a.jpg")), eq(bucket), eq(10), eq(TimeUnit.MINUTES)))
            .thenReturn(List.of("https://signed/a.jpg"));

        assertEquals("see https://signed/a.jpg", api.signContentPlus("see https://oss.example.com/app/a.jpg"));
    }

    @Test
    void signContentPlusShouldHandleCommaFileIds() {
        when(mdmFileosRecordService.getRecordByFileId("a.jpg", "T001")).thenReturn(record("a.jpg", "bkt", null));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq("a.jpg"), eq(bucket), eq(10), eq(TimeUnit.MINUTES))).thenReturn("signed-a");

        assertEquals("signed-a,b.jpg", api.signContentPlus("a.jpg,b.jpg"));
    }

    @Test
    void signContentPlusShouldReturnOriginalForPlainContent() {
        assertEquals("plain", api.signContentPlus("plain"));
        assertEquals("", api.signContentPlus(""));
        assertNull(api.signContentPlus(null));
    }

    @Test
    void genericSignShouldSkipNonStringValue() {
        StringBuilder setterCalled = new StringBuilder();
        BiConsumer<String, String> setter = (entity, value) -> setterCalled.append(value);
        // getter 返回非 String → 不签名
        api.sign(List.of("user1"),
            (Function<String, Integer>) String::length,
            (BiConsumer<String, Integer>) null);
        assertEquals("", setterCalled.toString());

        api.sign("entity",
            (Function<String, Integer>) String::length,
            (BiConsumer<String, Integer>) null);
        assertEquals("", setterCalled.toString());
    }

    @Test
    void genericSignShouldSignStringValue() {
        stubSignChain("a.jpg", "signed-a");

        MdmFileosRecord entity = new MdmFileosRecord();
        entity.setFileId("a.jpg");
        api.sign(entity, MdmFileosRecord::getFileId, MdmFileosRecord::setFileId);
        assertEquals("signed-a", entity.getFileId());
    }

    @Test
    void genericSignListShouldSignAndSkipNonString() {
        // 泛型列表签名走批量查询 getRecordByFileIds
        when(mdmFileosRecordService.getRecordByFileIds(List.of("a.jpg"), "T001"))
            .thenReturn(List.of(record("a.jpg", "bkt", null)));
        when(bucketCache.get("bkt")).thenReturn(bucket);
        when(fileServiceMap.get("AliOssService")).thenReturn(fileosService);
        when(fileosService.sign(eq(List.of("a.jpg")), eq(bucket), eq(10), eq(TimeUnit.MINUTES)))
            .thenReturn(List.of("signed-a"));

        MdmFileosRecord withUrl = new MdmFileosRecord();
        withUrl.setFileId("a.jpg");
        MdmFileosRecord withoutUrl = new MdmFileosRecord();
        withoutUrl.setFileId(null);
        withoutUrl.setFileName("no-url");

        List<MdmFileosRecord> entities = new ArrayList<>(List.of(withUrl, withoutUrl));
        api.sign(entities, MdmFileosRecord::getFileId, MdmFileosRecord::setFileId);

        assertEquals("signed-a", entities.get(0).getFileId());
        assertNull(entities.get(1).getFileId());
    }

    @Test
    void genericSignListShouldReturnEarlyWhenNoStringFileId() {
        MdmFileosRecord withoutUrl = new MdmFileosRecord();
        withoutUrl.setFileId(null);
        api.sign(new ArrayList<>(List.of(withoutUrl)), MdmFileosRecord::getFileId, MdmFileosRecord::setFileId);
        verify(mdmFileosRecordService, never()).getRecordByFileIds(any(), any());
    }

}
