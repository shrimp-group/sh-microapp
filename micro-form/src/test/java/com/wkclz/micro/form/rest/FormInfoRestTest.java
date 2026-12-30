package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.entity.FormInfo;
import com.wkclz.micro.form.bean.req.FormInfoCreateReq;
import com.wkclz.micro.form.bean.req.FormInfoInfoReq;
import com.wkclz.micro.form.bean.req.FormInfoPageReq;
import com.wkclz.micro.form.bean.req.FormInfoUpdateReq;
import com.wkclz.micro.form.bean.resp.FormInfoResp;
import com.wkclz.micro.form.cache.FormCache;
import com.wkclz.micro.form.service.FormInfoService;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 表单管理 REST 单元测试：分页/详情/创建/修改/删除，及缓存广播时机（update/remove 刷新、create 不刷新）
 */
@ExtendWith(MockitoExtension.class)
class FormInfoRestTest {

    @Mock
    private FormCache formCache;
    @Mock
    private FormInfoService formInfoService;

    @InjectMocks
    private FormInfoRest formRest;

    private FormInfo form(String formCode) {
        FormInfo form = new FormInfo();
        form.setId(1L);
        form.setFormCode(formCode);
        form.setFormName("表单");
        form.setCurrentVersion(0);
        return form;
    }

    @Test
    void formPageShouldConvertToResp() {
        when(formInfoService.getFormPage(any(FormInfo.class))).thenReturn(PageData.of(List.of(form("F1")), 1L));

        R<PageData<FormInfoResp>> result = formRest.formPage(new FormInfoPageReq());

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("F1", result.getData().getRecords().get(0).getFormCode());
    }

    @Test
    void formInfoShouldReturnResp() {
        when(formInfoService.getFormInfo(1L)).thenReturn(form("F1"));

        FormInfoInfoReq req = new FormInfoInfoReq();
        req.setId(1L);
        R<FormInfoResp> result = formRest.formInfo(req);

        assertEquals("F1", result.getData().getFormCode());
    }

    @Test
    void formCreateShouldNotClearCache() {
        when(formInfoService.create(any(FormInfo.class))).thenReturn(form("F1"));

        FormInfoCreateReq req = new FormInfoCreateReq();
        req.setFormCode("F1");
        req.setFormName("表单");
        R<FormInfoResp> result = formRest.formCreate(req);

        assertNotNull(result.getData());
        verify(formCache, never()).clearCache();
    }

    @Test
    void formUpdateShouldClearCache() {
        when(formInfoService.update(any(FormInfo.class))).thenReturn(form("F1"));

        FormInfoUpdateReq req = new FormInfoUpdateReq();
        req.setId(1L);
        req.setFormName("新名称");
        R<FormInfoResp> result = formRest.formUpdate(req);

        assertEquals("F1", result.getData().getFormCode());
        verify(formCache).clearCache();
    }

    @Test
    void formRemoveShouldClearCache() {
        when(formInfoService.remove(1L)).thenReturn(1);

        RemoveReq req = new RemoveReq();
        req.setId(1L);
        R<Integer> result = formRest.formRemove(req);

        assertEquals(1, result.getData());
        verify(formCache).clearCache();
    }

}
