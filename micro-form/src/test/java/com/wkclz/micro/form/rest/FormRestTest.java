package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.entity.Form;
import com.wkclz.micro.form.bean.req.FormCreateReq;
import com.wkclz.micro.form.bean.req.FormInfoReq;
import com.wkclz.micro.form.bean.req.FormPageReq;
import com.wkclz.micro.form.bean.req.FormUpdateReq;
import com.wkclz.micro.form.bean.resp.FormResp;
import com.wkclz.micro.form.cache.FormCache;
import com.wkclz.micro.form.service.FormService;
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
class FormRestTest {

    @Mock
    private FormCache formCache;
    @Mock
    private FormService formService;

    @InjectMocks
    private FormRest formRest;

    private Form form(String formCode) {
        Form form = new Form();
        form.setId(1L);
        form.setFormCode(formCode);
        form.setFormName("表单");
        form.setCurrentVersion(0);
        return form;
    }

    @Test
    void formPageShouldConvertToResp() {
        when(formService.getFormPage(any(Form.class))).thenReturn(PageData.of(List.of(form("F1")), 1L));

        R<PageData<FormResp>> result = formRest.formPage(new FormPageReq());

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("F1", result.getData().getRecords().get(0).getFormCode());
    }

    @Test
    void formInfoShouldReturnResp() {
        when(formService.getFormInfo(1L)).thenReturn(form("F1"));

        FormInfoReq req = new FormInfoReq();
        req.setId(1L);
        R<FormResp> result = formRest.formInfo(req);

        assertEquals("F1", result.getData().getFormCode());
    }

    @Test
    void formCreateShouldNotClearCache() {
        when(formService.create(any(Form.class))).thenReturn(form("F1"));

        FormCreateReq req = new FormCreateReq();
        req.setFormCode("F1");
        req.setFormName("表单");
        R<FormResp> result = formRest.formCreate(req);

        assertNotNull(result.getData());
        verify(formCache, never()).clearCache();
    }

    @Test
    void formUpdateShouldClearCache() {
        when(formService.update(any(Form.class))).thenReturn(form("F1"));

        FormUpdateReq req = new FormUpdateReq();
        req.setId(1L);
        req.setFormName("新名称");
        R<FormResp> result = formRest.formUpdate(req);

        assertEquals("F1", result.getData().getFormCode());
        verify(formCache).clearCache();
    }

    @Test
    void formRemoveShouldClearCache() {
        when(formService.remove(1L)).thenReturn(1);

        RemoveReq req = new RemoveReq();
        req.setId(1L);
        R<Integer> result = formRest.formRemove(req);

        assertEquals(1, result.getData());
        verify(formCache).clearCache();
    }

}
