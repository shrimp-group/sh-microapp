package com.wkclz.micro.fileos.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.fileos.bean.req.MultipartAbortReq;
import com.wkclz.micro.fileos.bean.req.MultipartCompleteReq;
import com.wkclz.micro.fileos.bean.req.MultipartUploadInitReq;
import com.wkclz.micro.fileos.bean.req.PresignCompleteReq;
import com.wkclz.micro.fileos.bean.req.PresignUploadReq;
import com.wkclz.micro.fileos.bean.resp.MultipartUploadInitResp;
import com.wkclz.micro.fileos.bean.resp.PresignUploadResp;
import com.wkclz.micro.fileos.bean.resp.RecordResp;
import com.wkclz.micro.fileos.bean.dto.CompletedPartInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 预签名上传 REST 测试（端点透传）
 */
@ExtendWith(MockitoExtension.class)
class FileosPresignRestTest {

    @Mock
    private com.wkclz.micro.fileos.api.FileosPresignUploadApi fileosPresignUploadApi;

    @InjectMocks
    private FileosPresignRest rest;

    @Test
    void presignUploadShouldDelegate() {
        when(fileosPresignUploadApi.presignUpload(any(PresignUploadReq.class)))
            .thenReturn(new PresignUploadResp());
        R<PresignUploadResp> result = rest.presignUpload(new PresignUploadReq());
        assertEquals(200, result.getCode());
    }

    @Test
    void presignUploadBatchShouldDelegate() {
        when(fileosPresignUploadApi.presignUploadBatch(anyList()))
            .thenReturn(List.of(new PresignUploadResp()));
        R<List<PresignUploadResp>> result = rest.presignUploadBatch(List.of(new PresignUploadReq()));
        assertEquals(1, result.getData().size());
    }

    @Test
    void multipartInitShouldDelegate() {
        when(fileosPresignUploadApi.initMultipartUpload(any(MultipartUploadInitReq.class)))
            .thenReturn(new MultipartUploadInitResp());
        assertEquals(200, rest.multipartInit(new MultipartUploadInitReq()).getCode());
    }

    @Test
    void multipartCompleteShouldDelegate() {
        when(fileosPresignUploadApi.completeMultipartUpload(any(MultipartCompleteReq.class)))
            .thenReturn(new RecordResp());
        MultipartCompleteReq req = new MultipartCompleteReq();
        req.setParts(List.of(new CompletedPartInfo()));
        assertEquals(200, rest.multipartComplete(req).getCode());
    }

    @Test
    void multipartAbortShouldDelegate() {
        R<Void> result = rest.multipartAbort(new MultipartAbortReq());
        assertEquals(200, result.getCode());
        verify(fileosPresignUploadApi).abortMultipartUpload(any(), any(), any(), any());
    }

    @Test
    void presignCompleteShouldDelegate() {
        when(fileosPresignUploadApi.presignComplete(any(PresignCompleteReq.class)))
            .thenReturn(new RecordResp());
        assertEquals(200, rest.presignComplete(new PresignCompleteReq()).getCode());
    }

    @Test
    void presignCompleteBatchShouldDelegate() {
        when(fileosPresignUploadApi.presignCompleteBatch(anyList()))
            .thenReturn(List.of(new RecordResp()));
        R<List<RecordResp>> result = rest.presignCompleteBatch(List.of(new PresignCompleteReq()));
        assertEquals(1, result.getData().size());
    }

}
