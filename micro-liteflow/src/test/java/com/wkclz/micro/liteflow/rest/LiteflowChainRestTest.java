package com.wkclz.micro.liteflow.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.liteflow.bean.entity.LiteflowChain;
import com.wkclz.micro.liteflow.bean.req.LiteflowChainCreateReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowChainInfoReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowChainPageReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowChainUpdateReq;
import com.wkclz.micro.liteflow.bean.resp.LiteflowChainPageResp;
import com.wkclz.micro.liteflow.bean.resp.LiteflowChainResp;
import com.wkclz.micro.liteflow.service.LiteflowChainService;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 规则链 REST 单元测试（mock Service，验证参数转发与 Resp 组装）
 */
@ExtendWith(MockitoExtension.class)
class LiteflowChainRestTest {

    @Mock
    private LiteflowChainService liteflowChainService;

    @InjectMocks
    private LiteflowChainRest rest;

    @Test
    void liteflowChainPageShouldConvertPageData() {
        LiteflowChainPageReq req = new LiteflowChainPageReq();
        req.setCurrent(1L);
        req.setSize(10L);
        req.setChainName("chain-1");
        LiteflowChain chain = new LiteflowChain();
        chain.setChainName("chain-1");
        when(liteflowChainService.getLiteflowChainPage(any(LiteflowChain.class)))
                .thenReturn(PageData.of(List.of(chain), 1L, 1L, 10L));

        R<PageData<LiteflowChainPageResp>> result = rest.liteflowChainPage(req);

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("chain-1", result.getData().getRecords().get(0).getChainName());
        ArgumentCaptor<LiteflowChain> captor = ArgumentCaptor.forClass(LiteflowChain.class);
        verify(liteflowChainService).getLiteflowChainPage(captor.capture());
        assertEquals("chain-1", captor.getValue().getChainName());
    }

    @Test
    void liteflowChainInfoShouldReturnErrorWhenNotFound() {
        LiteflowChainInfoReq req = new LiteflowChainInfoReq();
        req.setId(9L);
        when(liteflowChainService.selectById(9L)).thenReturn(null);

        R<LiteflowChainResp> result = rest.liteflowChainInfo(req);

        assertNull(result.getData());
        assertEquals("id is error", result.getMsg());
    }

    @Test
    void liteflowChainInfoShouldReturnRespWhenFound() {
        LiteflowChainInfoReq req = new LiteflowChainInfoReq();
        req.setId(1L);
        LiteflowChain chain = new LiteflowChain();
        chain.setId(1L);
        chain.setChainName("chain-1");
        chain.setElData("THEN(a, b)");
        when(liteflowChainService.selectById(1L)).thenReturn(chain);

        R<LiteflowChainResp> result = rest.liteflowChainInfo(req);

        assertEquals("chain-1", result.getData().getChainName());
        assertEquals("THEN(a, b)", result.getData().getElData());
    }

    @Test
    void liteflowChainCreateShouldDefaultEnableWhenAbsent() {
        LiteflowChainCreateReq req = new LiteflowChainCreateReq();
        req.setChainName("chain-1");
        when(liteflowChainService.create(any(LiteflowChain.class))).thenAnswer(invocation -> invocation.getArgument(0));

        R<LiteflowChainResp> result = rest.liteflowChainCreate(req);

        assertEquals("chain-1", result.getData().getChainName());
        ArgumentCaptor<LiteflowChain> captor = ArgumentCaptor.forClass(LiteflowChain.class);
        verify(liteflowChainService).create(captor.capture());
        assertEquals(1, captor.getValue().getEnable());
    }

    @Test
    void liteflowChainCreateShouldKeepEnableWhenPresent() {
        LiteflowChainCreateReq req = new LiteflowChainCreateReq();
        req.setChainName("chain-1");
        req.setEnable(0);
        when(liteflowChainService.create(any(LiteflowChain.class))).thenAnswer(invocation -> invocation.getArgument(0));

        R<LiteflowChainResp> result = rest.liteflowChainCreate(req);

        assertEquals(0, result.getData().getEnable());
    }

    @Test
    void liteflowChainUpdateShouldConvertAndReturnResp() {
        LiteflowChainUpdateReq req = new LiteflowChainUpdateReq();
        req.setId(1L);
        req.setChainName("chain-2");
        when(liteflowChainService.update(any(LiteflowChain.class))).thenAnswer(invocation -> invocation.getArgument(0));

        R<LiteflowChainResp> result = rest.liteflowChainUpdate(req);

        assertEquals("chain-2", result.getData().getChainName());
        ArgumentCaptor<LiteflowChain> captor = ArgumentCaptor.forClass(LiteflowChain.class);
        verify(liteflowChainService).update(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

    @Test
    void liteflowChainRemoveShouldDelegateDeleteById() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        R<Integer> result = rest.liteflowChainRemove(req);

        assertEquals(1, result.getData());
        ArgumentCaptor<LiteflowChain> captor = ArgumentCaptor.forClass(LiteflowChain.class);
        verify(liteflowChainService).deleteById(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

}
