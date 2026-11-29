package com.wkclz.micro.fileos.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.fileos.bean.req.SignUrlReq;
import com.wkclz.micro.fileos.bean.req.SignUrlsReq;
import com.wkclz.micro.fileos.bean.resp.SignUrlResp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 文件签名 REST 测试（过期分钟缺省分支）
 */
@ExtendWith(MockitoExtension.class)
class FileosSignRestTest {

    @Mock
    private com.wkclz.micro.fileos.api.FileosSignApi fileosSignApi;

    @InjectMocks
    private FileosSignRest rest;

    @Test
    void signUrlShouldUseDefaultExpireWhenBlank() {
        when(fileosSignApi.sign("f.jpg")).thenReturn("https://signed/f.jpg");
        SignUrlReq req = new SignUrlReq();
        req.setFileId("f.jpg");

        R<SignUrlResp> result = rest.signUrl(req);

        assertEquals("https://signed/f.jpg", result.getData().getUrl());
    }

    @Test
    void signUrlShouldUseCustomExpire() {
        when(fileosSignApi.sign(eq("f.jpg"), eq(30), eq(TimeUnit.MINUTES))).thenReturn("https://signed/f.jpg");
        SignUrlReq req = new SignUrlReq();
        req.setFileId("f.jpg");
        req.setExpireMinutes(30);

        assertEquals("https://signed/f.jpg", rest.signUrl(req).getData().getUrl());
    }

    @Test
    void signUrlsShouldUseDefaultExpireWhenBlank() {
        when(fileosSignApi.sign(List.of("f.jpg"))).thenReturn(List.of("https://signed/f.jpg"));
        SignUrlsReq req = new SignUrlsReq();
        req.setFileIds(List.of("f.jpg"));

        R<List<SignUrlResp>> result = rest.signUrls(req);

        assertEquals(1, result.getData().size());
    }

    @Test
    void signUrlsShouldUseCustomExpire() {
        when(fileosSignApi.sign(eq(List.of("f.jpg")), eq(30), eq(TimeUnit.MINUTES)))
            .thenReturn(List.of("https://signed/f.jpg"));
        SignUrlsReq req = new SignUrlsReq();
        req.setFileIds(List.of("f.jpg"));
        req.setExpireMinutes(30);

        assertEquals(1, rest.signUrls(req).getData().size());
    }

    @Test
    void signUrlShouldUseZeroExpireAsDefault() {
        when(fileosSignApi.sign("f.jpg")).thenReturn("https://signed/f.jpg");
        SignUrlReq req = new SignUrlReq();
        req.setFileId("f.jpg");
        req.setExpireMinutes(0);

        assertEquals("https://signed/f.jpg", rest.signUrl(req).getData().getUrl());
        org.mockito.Mockito.verify(fileosSignApi, org.mockito.Mockito.never())
            .sign(any(String.class), any(Integer.class), any(TimeUnit.class));
    }

}
