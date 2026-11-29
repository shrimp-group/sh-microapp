package com.wkclz.micro.wxmp.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.wxmp.bean.req.WxMaterialPageReq;
import com.wkclz.micro.wxmp.service.WxMaterialService;
import com.wkclz.micro.wxmp.rest.mp.WxMaterialRest;
import me.chanjar.weixin.mp.bean.material.WxMpMaterialFileBatchGetResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材与菜单 REST 单元测试
 * 覆盖：素材分页参数初始化与转发、菜单设置/删除
 */
@ExtendWith(MockitoExtension.class)
class WxMaterialRestTest {

    @Mock
    private WxMaterialService wxMaterialService;

    @InjectMocks
    private WxMaterialRest rest;

    @Test
    void wxmpMaterialBatchgetMaterialShouldInitPageAndForward() throws Exception {
        WxMpMaterialFileBatchGetResult result = new WxMpMaterialFileBatchGetResult();
        when(wxMaterialService.batchGetMaterial(eq("wx-app-1"), anyInt(), anyInt())).thenReturn(result);

        WxMaterialPageReq req = new WxMaterialPageReq();

        R<WxMpMaterialFileBatchGetResult> resp = rest.wxmpMaterialBatchgetMaterial("wx-app-1", req);

        assertNotNull(resp.getData());
        // PageReq.init 默认页码/条数：1 页 10 条 → offset=0, count=10
        verify(wxMaterialService).batchGetMaterial(eq("wx-app-1"), eq(0), eq(10));
    }

    @Test
    void wxmpMaterialBatchgetMaterialShouldUseCustomPage() throws Exception {
        when(wxMaterialService.batchGetMaterial(any(), anyInt(), anyInt()))
            .thenReturn(new WxMpMaterialFileBatchGetResult());

        WxMaterialPageReq req = new WxMaterialPageReq();
        req.setCurrent(3L);
        req.setSize(20L);

        rest.wxmpMaterialBatchgetMaterial("wx-app-1", req);

        // offset 为记录偏移量：(current-1)*size = 40
        verify(wxMaterialService).batchGetMaterial(eq("wx-app-1"), eq(40), eq(20));
    }

    @Test
    void wxmpMenuUpdateShouldDelegateToService() throws Exception {
        when(wxMaterialService.updateMenu("wx-app-1")).thenReturn("ok");

        R<String> result = rest.wxmpMenuUpdate("wx-app-1");

        assertEquals("ok", result.getData());
        verify(wxMaterialService).updateMenu("wx-app-1");
    }

    @Test
    void wxmpMenuDeleteShouldDelegateToService() throws Exception {
        R<Void> result = rest.wxmpMenuDelete("wx-app-1");

        assertNotNull(result);
        verify(wxMaterialService).deleteMenu("wx-app-1");
    }

}
