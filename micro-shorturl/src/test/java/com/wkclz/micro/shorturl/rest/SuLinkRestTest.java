package com.wkclz.micro.shorturl.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.shorturl.bean.entity.SuLink;
import com.wkclz.micro.shorturl.bean.req.SuLinkPageReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkStatusReq;
import com.wkclz.micro.shorturl.bean.req.SuLinkUpdateReq;
import com.wkclz.micro.shorturl.bean.resp.SuLinkResp;
import com.wkclz.micro.shorturl.service.SuLinkService;
import com.wkclz.web.bean.IdReq;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 短链管理 REST 层单元测试：mock Service，验证分页 shortUrl 填充、详情两分支与参数转发
 */
@ExtendWith(MockitoExtension.class)
class SuLinkRestTest {

    private static final String SHORT_URL = "https://s.example.com/d/abc234";

    @Mock
    private SuLinkService suLinkService;

    @InjectMocks
    private SuLinkRest rest;

    private SuLink link() {
        SuLink link = new SuLink();
        link.setId(1L);
        link.setShortCode("abc234");
        link.setTargetUrl("https://example.com/a");
        link.setBizType("promo");
        return link;
    }

    @Test
    void suLinkPageShouldFillShortUrl() {
        PageData<SuLink> page = PageData.of(List.of(link()), 1L, 10L);
        when(suLinkService.getLinkPage(any(SuLinkPageReq.class))).thenReturn(page);
        when(suLinkService.buildShortUrl("abc234")).thenReturn(SHORT_URL);

        R<PageData<SuLinkResp>> result = rest.suLinkPage(new SuLinkPageReq());

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("abc234", result.getData().getRecords().get(0).getShortCode());
        assertEquals(SHORT_URL, result.getData().getRecords().get(0).getShortUrl());
    }

    @Test
    void suLinkInfoShouldReturnRespWhenExist() {
        when(suLinkService.selectById(1L)).thenReturn(link());
        when(suLinkService.buildShortUrl("abc234")).thenReturn(SHORT_URL);

        IdReq req = new IdReq();
        req.setId(1L);
        R<SuLinkResp> result = rest.suLinkInfo(req);

        assertNotNull(result.getData());
        assertEquals("abc234", result.getData().getShortCode());
        assertEquals(SHORT_URL, result.getData().getShortUrl());
    }

    @Test
    void suLinkInfoShouldReturnErrorWhenNotExist() {
        when(suLinkService.selectById(1L)).thenReturn(null);

        IdReq req = new IdReq();
        req.setId(1L);
        R<SuLinkResp> result = rest.suLinkInfo(req);

        assertNull(result.getData());
        verify(suLinkService, never()).buildShortUrl(anyString());
    }

    @Test
    void suLinkUpdateShouldForwardAndAssembleResp() {
        SuLinkUpdateReq req = new SuLinkUpdateReq();
        req.setId(1L);
        req.setTargetUrl("https://example.com/b");
        req.setRemark("新备注");
        req.setVersion(1);
        SuLink updated = link();
        updated.setTargetUrl("https://example.com/b");
        when(suLinkService.updateTarget(any(SuLinkUpdateReq.class))).thenReturn(updated);
        when(suLinkService.buildShortUrl("abc234")).thenReturn(SHORT_URL);

        R<SuLinkResp> result = rest.suLinkUpdate(req);

        assertNotNull(result.getData());
        assertEquals("https://example.com/b", result.getData().getTargetUrl());
        assertEquals(SHORT_URL, result.getData().getShortUrl());
        verify(suLinkService).updateTarget(req);
    }

    @Test
    void suLinkStatusShouldForwardAndAssembleResp() {
        SuLinkStatusReq req = new SuLinkStatusReq();
        req.setId(1L);
        req.setStatus(0);
        SuLink updated = link();
        updated.setStatus(0);
        when(suLinkService.updateStatus(any(SuLinkStatusReq.class))).thenReturn(updated);
        when(suLinkService.buildShortUrl("abc234")).thenReturn(SHORT_URL);

        R<SuLinkResp> result = rest.suLinkStatus(req);

        assertNotNull(result.getData());
        assertEquals(0, result.getData().getStatus());
        assertEquals(SHORT_URL, result.getData().getShortUrl());
        verify(suLinkService).updateStatus(req);
    }

    @Test
    void suLinkRemoveShouldForwardAndReturnRows() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);
        when(suLinkService.remove(req)).thenReturn(1);

        R<Integer> result = rest.suLinkRemove(req);

        assertEquals(1, result.getData());
        verify(suLinkService).remove(req);
    }

}
