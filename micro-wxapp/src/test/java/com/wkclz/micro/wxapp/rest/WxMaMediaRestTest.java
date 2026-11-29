package com.wkclz.micro.wxapp.rest;

import cn.binarywang.wx.miniapp.api.WxMaMediaService;
import cn.binarywang.wx.miniapp.api.WxMaService;
import com.wkclz.core.base.R;
import com.wkclz.micro.wxapp.config.WxMaConfiguration;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.Part;
import me.chanjar.weixin.common.bean.result.WxMediaUploadResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 小程序临时素材 REST 单元测试
 * uploadMedia 依赖 StandardServletMultipartResolver 真实解析 request.getParts()，
 * 故 mock jakarta Part 提供表单文件描述（multipart 判定走 Content-Type 前缀）
 */
@ExtendWith(MockitoExtension.class)
class WxMaMediaRestTest {

    @Mock
    private WxMaConfiguration configuration;

    @InjectMocks
    private WxMaMediaRest rest;

    @Test
    void uploadMediaShouldReturnEmptyWhenRequestNotMultipart() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);

        R<List<String>> result = rest.uploadMedia(request);

        assertTrue(result.getData().isEmpty());
    }

    @Test
    void uploadMediaShouldUploadEachFileAndReturnMediaIds() throws Exception {
        WxMaService wxService = mock(WxMaService.class);
        WxMaMediaService mediaService = mock(WxMaMediaService.class);
        when(configuration.getMaService()).thenReturn(wxService);
        when(wxService.getMediaService()).thenReturn(mediaService);
        WxMediaUploadResult uploadResult = new WxMediaUploadResult();
        uploadResult.setMediaId("m1");
        when(mediaService.uploadMedia(anyString(), any(File.class))).thenReturn(uploadResult);

        Part part = transferablePart();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getContentType()).thenReturn("multipart/form-data; boundary=x");
        when(request.getParts()).thenReturn(List.of(part));

        R<List<String>> result = rest.uploadMedia(request);

        assertEquals(List.of("m1"), result.getData());
        verify(mediaService).uploadMedia(anyString(), any(File.class));
    }

    @Test
    void uploadMediaShouldSkipFileWhenTransferFails() throws Exception {
        // IOException 在 transferTo 阶段抛出，getMediaService() 不会被调用，无需桩
        WxMaService wxService = mock(WxMaService.class);
        WxMaMediaService mediaService = mock(WxMaMediaService.class);
        when(configuration.getMaService()).thenReturn(wxService);

        Part part = mock(Part.class);
        when(part.getHeader("Content-Disposition"))
            .thenReturn("form-data; name=\"file\"; filename=\"a.png\"");
        when(part.getName()).thenReturn("file");
        doThrow(new java.io.IOException("io")).when(part).write(anyString());
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getContentType()).thenReturn("multipart/form-data; boundary=x");
        when(request.getParts()).thenReturn(List.of(part));

        R<List<String>> result = rest.uploadMedia(request);

        assertTrue(result.getData().isEmpty());
        verify(mediaService, never()).uploadMedia(anyString(), any(File.class));
    }

    @Test
    void getMediaShouldDelegateToMediaService() throws Exception {
        WxMaService wxService = mock(WxMaService.class);
        WxMaMediaService mediaService = mock(WxMaMediaService.class);
        when(configuration.getMaService()).thenReturn(wxService);
        when(wxService.getMediaService()).thenReturn(mediaService);
        File expected = File.createTempFile("media", ".bin");
        when(mediaService.getMedia("m1")).thenReturn(expected);

        File actual = rest.getMedia("m1");

        assertSame(expected, actual);
    }

    /**
     * 可正常 transferTo 的文件 Part（write 无操作后回退走 InputStream 拷贝）
     */
    private Part transferablePart() throws Exception {
        Part part = mock(Part.class);
        when(part.getHeader("Content-Disposition"))
            .thenReturn("form-data; name=\"file\"; filename=\"a.png\"");
        when(part.getName()).thenReturn("file");
        when(part.getInputStream())
            .thenReturn(new ByteArrayInputStream("data".getBytes(StandardCharsets.UTF_8)));
        return part;
    }

}
