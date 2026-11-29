package com.wkclz.micro.liteflow.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.liteflow.bean.entity.LiteflowScript;
import com.wkclz.micro.liteflow.bean.req.LiteflowScriptCreateReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowScriptInfoReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowScriptPageReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowScriptUpdateReq;
import com.wkclz.micro.liteflow.bean.resp.LiteflowScriptPageResp;
import com.wkclz.micro.liteflow.bean.resp.LiteflowScriptResp;
import com.wkclz.micro.liteflow.service.LiteflowScriptService;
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
 * 脚本 REST 单元测试（mock Service，验证参数转发与 Resp 组装）
 */
@ExtendWith(MockitoExtension.class)
class LiteflowScriptRestTest {

    @Mock
    private LiteflowScriptService liteflowScriptService;

    @InjectMocks
    private LiteflowScriptRest rest;

    @Test
    void liteflowScriptPageShouldConvertPageData() {
        LiteflowScriptPageReq req = new LiteflowScriptPageReq();
        req.setCurrent(1L);
        req.setSize(10L);
        req.setScriptId("S1");
        LiteflowScript script = new LiteflowScript();
        script.setScriptId("S1");
        when(liteflowScriptService.getLiteflowScriptPage(any(LiteflowScript.class)))
                .thenReturn(PageData.of(List.of(script), 1L, 1L, 10L));

        R<PageData<LiteflowScriptPageResp>> result = rest.liteflowScriptPage(req);

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("S1", result.getData().getRecords().get(0).getScriptId());
        ArgumentCaptor<LiteflowScript> captor = ArgumentCaptor.forClass(LiteflowScript.class);
        verify(liteflowScriptService).getLiteflowScriptPage(captor.capture());
        assertEquals("S1", captor.getValue().getScriptId());
    }

    @Test
    void liteflowScriptInfoShouldReturnErrorWhenNotFound() {
        LiteflowScriptInfoReq req = new LiteflowScriptInfoReq();
        req.setId(9L);
        when(liteflowScriptService.selectById(9L)).thenReturn(null);

        R<LiteflowScriptResp> result = rest.liteflowScriptInfo(req);

        assertNull(result.getData());
        assertEquals("id is error", result.getMsg());
    }

    @Test
    void liteflowScriptInfoShouldReturnRespWhenFound() {
        LiteflowScriptInfoReq req = new LiteflowScriptInfoReq();
        req.setId(1L);
        LiteflowScript script = new LiteflowScript();
        script.setId(1L);
        script.setScriptId("S1");
        script.setScriptLanguage("groovy");
        when(liteflowScriptService.selectById(1L)).thenReturn(script);

        R<LiteflowScriptResp> result = rest.liteflowScriptInfo(req);

        assertEquals("S1", result.getData().getScriptId());
        assertEquals("groovy", result.getData().getScriptLanguage());
    }

    @Test
    void liteflowScriptCreateShouldDefaultEnableWhenAbsent() {
        LiteflowScriptCreateReq req = new LiteflowScriptCreateReq();
        req.setScriptId("S1");
        req.setScriptName("script");
        when(liteflowScriptService.create(any(LiteflowScript.class))).thenAnswer(invocation -> invocation.getArgument(0));

        R<LiteflowScriptResp> result = rest.liteflowScriptCreate(req);

        assertEquals("S1", result.getData().getScriptId());
        ArgumentCaptor<LiteflowScript> captor = ArgumentCaptor.forClass(LiteflowScript.class);
        verify(liteflowScriptService).create(captor.capture());
        assertEquals(1, captor.getValue().getEnable());
    }

    @Test
    void liteflowScriptCreateShouldKeepEnableWhenPresent() {
        LiteflowScriptCreateReq req = new LiteflowScriptCreateReq();
        req.setScriptId("S1");
        req.setScriptName("script");
        req.setEnable(0);
        when(liteflowScriptService.create(any(LiteflowScript.class))).thenAnswer(invocation -> invocation.getArgument(0));

        R<LiteflowScriptResp> result = rest.liteflowScriptCreate(req);

        assertEquals(0, result.getData().getEnable());
    }

    @Test
    void liteflowScriptUpdateShouldConvertAndReturnResp() {
        LiteflowScriptUpdateReq req = new LiteflowScriptUpdateReq();
        req.setId(1L);
        req.setScriptId("S2");
        when(liteflowScriptService.update(any(LiteflowScript.class))).thenAnswer(invocation -> invocation.getArgument(0));

        R<LiteflowScriptResp> result = rest.liteflowScriptUpdate(req);

        assertEquals("S2", result.getData().getScriptId());
        ArgumentCaptor<LiteflowScript> captor = ArgumentCaptor.forClass(LiteflowScript.class);
        verify(liteflowScriptService).update(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

    @Test
    void liteflowScriptRemoveShouldDelegateDeleteById() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        R<Integer> result = rest.liteflowScriptRemove(req);

        assertEquals(1, result.getData());
        ArgumentCaptor<LiteflowScript> captor = ArgumentCaptor.forClass(LiteflowScript.class);
        verify(liteflowScriptService).deleteById(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

}
