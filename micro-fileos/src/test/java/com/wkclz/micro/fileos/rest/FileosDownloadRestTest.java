package com.wkclz.micro.fileos.rest;

import com.wkclz.micro.fileos.bean.entity.MdmFileosBucket;
import com.wkclz.micro.fileos.bean.entity.MdmFileosRecord;
import com.wkclz.micro.fileos.helper.BucketCache;
import com.wkclz.micro.fileos.service.MdmFileosRecordService;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 文件下载 REST 测试（Range 处理/异常兜底）
 */
@ExtendWith(MockitoExtension.class)
class FileosDownloadRestTest {

    @Mock
    private com.wkclz.micro.fileos.api.FileosDownloadApi fileosDownloadApi;

    @Mock
    private MdmFileosRecordService mdmFileosRecordService;

    @Mock
    private BucketCache bucketCache;

    @InjectMocks
    private FileosDownloadRest rest;

    private MdmFileosRecord record(Long fileSize) {
        MdmFileosRecord record = new MdmFileosRecord();
        record.setFileId("app/dev/f.jpg");
        record.setFileName("f.jpg");
        record.setFileSize(fileSize);
        record.setBucketName("bkt");
        return record;
    }

    private HttpServletResponse response() throws java.io.IOException {
        HttpServletResponse response = mock(HttpServletResponse.class);
        ServletOutputStream out = mock(ServletOutputStream.class);
        lenient().when(response.getOutputStream()).thenReturn(out);
        return response;
    }

    private InputStream stream(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void downloadShouldReturn404WhenRecordMissing() throws Exception {
        when(mdmFileosRecordService.getRecordByFileId("f.jpg", null)).thenReturn(null);
        HttpServletResponse response = response();

        rest.download("f.jpg", mock(HttpServletRequest.class), response);

        verify(response).setStatus(HttpServletResponse.SC_NOT_FOUND);
        verify(fileosDownloadApi, never()).download(any(String.class));
    }

    @Test
    void downloadShouldReturn500WhenBucketMissing() throws Exception {
        when(mdmFileosRecordService.getRecordByFileId("f.jpg", null)).thenReturn(record(10L));
        when(bucketCache.get("bkt")).thenReturn(null);
        HttpServletResponse response = response();

        rest.download("f.jpg", mock(HttpServletRequest.class), response);

        verify(response).setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
    }

    @Test
    void downloadShouldStreamFullFile() throws Exception {
        when(mdmFileosRecordService.getRecordByFileId("f.jpg", null)).thenReturn(record(4L));
        when(bucketCache.get("bkt")).thenReturn(new MdmFileosBucket());
        when(fileosDownloadApi.download("f.jpg")).thenReturn(stream("data"));
        HttpServletResponse response = response();

        rest.download("f.jpg", mock(HttpServletRequest.class), response);

        verify(response).setContentLengthLong(4L);
        verify(response).setHeader("Accept-Ranges", "bytes");
    }

    @Test
    void downloadShouldStreamRangeFile() throws Exception {
        when(mdmFileosRecordService.getRecordByFileId("f.jpg", null)).thenReturn(record(10L));
        when(bucketCache.get("bkt")).thenReturn(new MdmFileosBucket());
        when(fileosDownloadApi.download("f.jpg", 2L, 4L)).thenReturn(stream("data"));
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("Range")).thenReturn("bytes=2-5");
        HttpServletResponse response = response();


        rest.download("f.jpg", request, response);

        verify(response).setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
        verify(response).setHeader("Content-Range", "bytes 2-5/10");
        verify(response).setContentLengthLong(4L);
    }

    @Test
    void downloadShouldUseFileSizeWhenRangeEndMissing() throws Exception {
        when(mdmFileosRecordService.getRecordByFileId("f.jpg", null)).thenReturn(record(10L));
        when(bucketCache.get("bkt")).thenReturn(new MdmFileosBucket());
        when(fileosDownloadApi.download("f.jpg", 2L, 8L)).thenReturn(stream("data"));
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("Range")).thenReturn("bytes=2-");
        HttpServletResponse response = response();

        rest.download("f.jpg", request, response);

        verify(response).setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
    }

    @Test
    void downloadShouldReturn500WhenDownloadFails() throws Exception {
        when(mdmFileosRecordService.getRecordByFileId("f.jpg", null)).thenReturn(record(10L));
        when(bucketCache.get("bkt")).thenReturn(new MdmFileosBucket());
        when(fileosDownloadApi.download("f.jpg")).thenThrow(new RuntimeException("boom"));
        HttpServletResponse response = response();

        rest.download("f.jpg", mock(HttpServletRequest.class), response);

        verify(response).setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
    }

    @Test
    void downloadShouldReturn500WhenOutputStreamFails() throws Exception {
        when(mdmFileosRecordService.getRecordByFileId("f.jpg", null)).thenReturn(record(10L));
        when(bucketCache.get("bkt")).thenReturn(new MdmFileosBucket());
        when(fileosDownloadApi.download("f.jpg")).thenReturn(stream("data"));
        HttpServletResponse response = mock(HttpServletResponse.class);
        ServletOutputStream out = mock(ServletOutputStream.class);
        when(response.getOutputStream()).thenReturn(out);
        doThrow(new java.io.IOException("broken")).when(out).write(any(byte[].class), any(int.class), any(int.class));

        rest.download("f.jpg", mock(HttpServletRequest.class), response);

        verify(response).setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
    }

}
