package com.wkclz.micro.fileos.bean;

import com.wkclz.micro.fileos.bean.dto.CompletedPartInfo;
import com.wkclz.micro.fileos.bean.dto.ImageProcessParam;
import com.wkclz.micro.fileos.bean.dto.PresignedPartInfo;
import com.wkclz.micro.fileos.bean.entity.MdmFileosBucket;
import com.wkclz.micro.fileos.bean.entity.MdmFileosDirectory;
import com.wkclz.micro.fileos.bean.entity.MdmFileosMultipart;
import com.wkclz.micro.fileos.bean.entity.MdmFileosRecord;
import com.wkclz.micro.fileos.bean.enums.ContentTypeEnum;
import com.wkclz.micro.fileos.bean.enums.OssSpEnum;
import com.wkclz.micro.fileos.bean.enums.UploadStatusEnum;
import com.wkclz.micro.fileos.bean.enums.UploadTypeEnum;
import com.wkclz.micro.fileos.bean.req.BucketCreateReq;
import com.wkclz.micro.fileos.bean.req.BucketInfoReq;
import com.wkclz.micro.fileos.bean.req.BucketOptionsReq;
import com.wkclz.micro.fileos.bean.req.BucketPageReq;
import com.wkclz.micro.fileos.bean.req.BucketRemoveReq;
import com.wkclz.micro.fileos.bean.req.BucketUpdateReq;
import com.wkclz.micro.fileos.bean.req.DirectoryInfoReq;
import com.wkclz.micro.fileos.bean.req.DirectoryListReq;
import com.wkclz.micro.fileos.bean.req.DirectoryTreeReq;
import com.wkclz.micro.fileos.bean.req.DownloadReq;
import com.wkclz.micro.fileos.bean.req.MultipartAbortReq;
import com.wkclz.micro.fileos.bean.req.MultipartCompleteReq;
import com.wkclz.micro.fileos.bean.req.MultipartUploadInitReq;
import com.wkclz.micro.fileos.bean.req.PresignCompleteReq;
import com.wkclz.micro.fileos.bean.req.PresignUploadReq;
import com.wkclz.micro.fileos.bean.req.RecordInfoReq;
import com.wkclz.micro.fileos.bean.req.RecordPageReq;
import com.wkclz.micro.fileos.bean.req.RecordRemoveReq;
import com.wkclz.micro.fileos.bean.req.SignUrlReq;
import com.wkclz.micro.fileos.bean.req.SignUrlsReq;
import com.wkclz.micro.fileos.bean.req.UploadSimpleReq;
import com.wkclz.micro.fileos.bean.resp.BucketResp;
import com.wkclz.micro.fileos.bean.resp.DirectoryResp;
import com.wkclz.micro.fileos.bean.resp.DirectoryTreeResp;
import com.wkclz.micro.fileos.bean.resp.MultipartUploadInitResp;
import com.wkclz.micro.fileos.bean.resp.PresignUploadResp;
import com.wkclz.micro.fileos.bean.resp.RecordResp;
import com.wkclz.micro.fileos.bean.resp.SignUrlResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * bean 包 copy/copyIfNotNull 覆盖。
 *
 * <p>实体 copy 约定不拷贝 BaseEntity 查询类字段（createByName/orderBy/keyword 等），
 * CopyCoverageTestSupport 的字段级全等断言与之冲突，故实体部分改为直接调用做行覆盖；
 * 无手写拷贝方法的 dto/req/resp/enum 仍走 support 扫描（自动跳过）。
 */
class BeanCopyCoverageTest {

    @Test
    void shouldCoverEntityCopyMethods() {
        // MdmFileosBucket
        MdmFileosBucket bucketSource = new MdmFileosBucket();
        bucketSource.setId(1L);
        bucketSource.setBucketName("bkt");
        bucketSource.setTenantCode("T001");
        bucketSource.setDefaultFlag(1);
        assertEquals("bkt", MdmFileosBucket.copy(bucketSource, null).getBucketName());
        assertNotNull(MdmFileosBucket.copy(null, new MdmFileosBucket()));
        assertEquals("bkt", MdmFileosBucket.copyIfNotNull(bucketSource, new MdmFileosBucket()).getBucketName());
        assertNotNull(MdmFileosBucket.copyIfNotNull(null, new MdmFileosBucket()));

        // MdmFileosRecord
        MdmFileosRecord recordSource = new MdmFileosRecord();
        recordSource.setId(2L);
        recordSource.setFileId("a/b/c.jpg");
        recordSource.setFileSize(100L);
        assertEquals("a/b/c.jpg", MdmFileosRecord.copy(recordSource, null).getFileId());
        assertNotNull(MdmFileosRecord.copy(null, new MdmFileosRecord()));
        assertEquals("a/b/c.jpg", MdmFileosRecord.copyIfNotNull(recordSource, new MdmFileosRecord()).getFileId());
        assertNotNull(MdmFileosRecord.copyIfNotNull(null, new MdmFileosRecord()));

        // MdmFileosDirectory
        MdmFileosDirectory dirSource = new MdmFileosDirectory();
        dirSource.setId(3L);
        dirSource.setDirPath("a/b");
        dirSource.setFileCount(5L);
        assertEquals("a/b", MdmFileosDirectory.copy(dirSource, null).getDirPath());
        assertNotNull(MdmFileosDirectory.copy(null, new MdmFileosDirectory()));
        assertEquals("a/b", MdmFileosDirectory.copyIfNotNull(dirSource, new MdmFileosDirectory()).getDirPath());
        assertNotNull(MdmFileosDirectory.copyIfNotNull(null, new MdmFileosDirectory()));

        // MdmFileosMultipart
        MdmFileosMultipart multipartSource = new MdmFileosMultipart();
        multipartSource.setId(4L);
        multipartSource.setUploadId("up-1");
        multipartSource.setPartCount(3);
        assertEquals("up-1", MdmFileosMultipart.copy(multipartSource, null).getUploadId());
        assertNotNull(MdmFileosMultipart.copy(null, new MdmFileosMultipart()));
        assertEquals("up-1", MdmFileosMultipart.copyIfNotNull(multipartSource, new MdmFileosMultipart()).getUploadId());
        assertNotNull(MdmFileosMultipart.copyIfNotNull(null, new MdmFileosMultipart()));
    }

    @Test
    void shouldScanAllBeanClassesWithoutCopyMethods() {
        CopyCoverageTestSupport.coverAll(List.of(
            // dto
            CompletedPartInfo.class,
            ImageProcessParam.class,
            PresignedPartInfo.class,
            // enums
            ContentTypeEnum.class,
            OssSpEnum.class,
            UploadStatusEnum.class,
            UploadTypeEnum.class,
            // req
            BucketCreateReq.class,
            BucketInfoReq.class,
            BucketOptionsReq.class,
            BucketPageReq.class,
            BucketRemoveReq.class,
            BucketUpdateReq.class,
            DirectoryInfoReq.class,
            DirectoryListReq.class,
            DirectoryTreeReq.class,
            DownloadReq.class,
            MultipartAbortReq.class,
            MultipartCompleteReq.class,
            MultipartUploadInitReq.class,
            PresignCompleteReq.class,
            PresignUploadReq.class,
            RecordInfoReq.class,
            RecordPageReq.class,
            RecordRemoveReq.class,
            SignUrlReq.class,
            SignUrlsReq.class,
            UploadSimpleReq.class,
            // resp
            BucketResp.class,
            DirectoryResp.class,
            DirectoryTreeResp.class,
            MultipartUploadInitResp.class,
            PresignUploadResp.class,
            RecordResp.class,
            SignUrlResp.class
        ));
    }

}
