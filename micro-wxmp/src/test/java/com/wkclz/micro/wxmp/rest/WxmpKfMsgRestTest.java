package com.wkclz.micro.wxmp.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.wxmp.bean.entity.WxmpKfMsg;
import com.wkclz.micro.wxmp.bean.req.WxmpKfMsgInfoReq;
import com.wkclz.micro.wxmp.bean.req.WxmpKfMsgPageReq;
import com.wkclz.micro.wxmp.bean.resp.WxmpKfMsgPageResp;
import com.wkclz.micro.wxmp.bean.resp.WxmpKfMsgResp;
import com.wkclz.micro.wxmp.service.WxmpKfMsgService;
import com.wkclz.micro.wxmp.rest.manager.WxmpKfMsgRest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 客服消息管理端 REST 单元测试
 * 覆盖：分页查询参数转发、详情查询与 Resp 组装
 */
@ExtendWith(MockitoExtension.class)
class WxmpKfMsgRestTest {

    @Mock
    private WxmpKfMsgService wxmpKfMsgService;

    @InjectMocks
    private WxmpKfMsgRest rest;

    @Test
    void wxmpKfMsgPageShouldDelegateToService() {
        WxmpKfMsgPageResp resp = new WxmpKfMsgPageResp();
        PageData<WxmpKfMsgPageResp> page = PageData.of(List.of(resp), 1L, 1L, 10L);
        when(wxmpKfMsgService.getKfMsgPage(any(WxmpKfMsg.class))).thenReturn(page);

        WxmpKfMsgPageReq req = new WxmpKfMsgPageReq();

        R<PageData<WxmpKfMsgPageResp>> result = rest.wxmpKfMsgPage(req);

        assertEquals(1, result.getData().getRecords().size());
        verify(wxmpKfMsgService).getKfMsgPage(any(WxmpKfMsg.class));
    }

    @Test
    void wxmpKfMsgInfoShouldQueryByIdAndConvert() {
        WxmpKfMsg msg = new WxmpKfMsg();
        msg.setId(1L);
        msg.setContent("hello");
        when(wxmpKfMsgService.selectById(1L)).thenReturn(msg);

        WxmpKfMsgInfoReq req = new WxmpKfMsgInfoReq();
        req.setId(1L);

        R<WxmpKfMsgResp> result = rest.wxmpKfMsgInfo(req);

        assertEquals("hello", result.getData().getContent());
        verify(wxmpKfMsgService).selectById(1L);
    }

}
