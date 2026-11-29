package com.wkclz.micro.fileos.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.fileos.bean.req.MultipartAbortReq;
import com.wkclz.micro.fileos.bean.req.MultipartCompleteReq;
import com.wkclz.micro.fileos.bean.req.MultipartUploadInitReq;
import com.wkclz.micro.fileos.bean.req.UploadSimpleReq;
import com.wkclz.micro.fileos.bean.dto.CompletedPartInfo;
import com.wkclz.micro.fileos.bean.resp.MultipartUploadInitResp;
import com.wkclz.micro.fileos.bean.resp.RecordResp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 上传 REST 测试（简单/公开/分片端点透传）
 */
@ExtendWith(MockitoExtension.class)
class FileosUploadRestTest {

    @Mock
    private com.wkclz.micro.fileos.api.FileosUploadApi fileosUploadApi;

    @InjectMocks
    private FileosUploadRest rest;

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "f.jpg", null, new byte[]{1});
    }

    @Test
    void uploadSimpleShouldDelegate() {
        when(fileosUploadApi.upload(any(MockMultipartFile.class), any(UploadSimpleReq.class)))
            .thenReturn(new RecordResp());

        R<RecordResp> result = rest.uploadSimple(file(), new UploadSimpleReq());

        assertEquals(200, result.getCode());
    }

    @Test
    void uploadSimplePublicShouldForcePublicFlag() {
        when(fileosUploadApi.upload(any(MockMultipartFile.class), any(UploadSimpleReq.class)))
            .thenReturn(new RecordResp());
        UploadSimpleReq req = new UploadSimpleReq();

        rest.uploadSimplePublic(file(), req);

        assertEquals(Boolean.TRUE, req.getIsPublic());
        verify(fileosUploadApi).upload(any(MockMultipartFile.class), eq(req));
    }

    @Test
    void multipartInitShouldDelegate() {
        when(fileosUploadApi.initMultipartUpload(any(MultipartUploadInitReq.class)))
            .thenReturn(new MultipartUploadInitResp());
        assertEquals(200, rest.multipartInit(new MultipartUploadInitReq()).getCode());
    }

    @Test
    void multipartCompleteShouldDelegate() {
        when(fileosUploadApi.completeMultipartUpload(any(MultipartCompleteReq.class)))
            .thenReturn(new RecordResp());
        MultipartCompleteReq req = new MultipartCompleteReq();
        req.setParts(java.util.List.of(new CompletedPartInfo()));
        assertEquals(200, rest.multipartComplete(req).getCode());
    }

    @Test
    void multipartAbortShouldDelegate() {
        MultipartAbortReq req = new MultipartAbortReq();
        req.setUploadId("up-1");
        req.setFileId("f.jpg");
        req.setBucketName("bkt");
        req.setOssSp("ALI_OSS");

        assertEquals(200, rest.multipartAbort(req).getCode());
        verify(fileosUploadApi).abortMultipartUpload("up-1", "f.jpg", "bkt", "ALI_OSS");
    }

}
