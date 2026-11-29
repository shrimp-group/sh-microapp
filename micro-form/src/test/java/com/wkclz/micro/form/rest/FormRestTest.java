package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.dto.MdmFormDto;
import com.wkclz.micro.form.bean.entity.MdmFormItem;
import com.wkclz.micro.form.bean.req.MdmFormCreateReq;
import com.wkclz.micro.form.bean.req.MdmFormInfoReq;
import com.wkclz.micro.form.bean.req.MdmFormPageReq;
import com.wkclz.micro.form.bean.req.MdmFormUpdateReq;
import com.wkclz.micro.form.bean.resp.MdmFormPageResp;
import com.wkclz.micro.form.bean.resp.MdmFormResp;
import com.wkclz.micro.form.cache.FormCache;
import com.wkclz.micro.form.service.FormTableInfoService;
import com.wkclz.micro.form.service.MdmFormService;
import com.wkclz.mybatis.bean.ColumnQuery;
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
 * 表单管理 REST 单元测试：分页/详情/创建/修改/删除/数据库字段
 * 覆盖 parmCheck 的输入项默认值填充（clearable/sort/formCode）
 */
@ExtendWith(MockitoExtension.class)
class FormRestTest {

    @Mock
    private FormCache formCache;
    @Mock
    private MdmFormService mdmFormService;
    @Mock
    private FormTableInfoService formTableInfoService;

    @InjectMocks
    private FormRest formRest;

    private PageData<MdmFormDto> oneFormPage() {
        MdmFormDto dto = new MdmFormDto();
        dto.setFormCode("F1");
        return PageData.of(List.of(dto), 1L);
    }

    @Test
    void mdmFormPageShouldConvertToResp() {
        when(mdmFormService.getFormPage(any(MdmFormDto.class))).thenReturn(oneFormPage());

        R<PageData<MdmFormPageResp>> result = formRest.mdmFormPage(new MdmFormPageReq());

        assertEquals(1, result.getData().getRecords().size());
        assertEquals("F1", result.getData().getRecords().get(0).getFormCode());
    }

    @Test
    void mdmFormInfoShouldConvertWithItems() {
        MdmFormDto dto = new MdmFormDto();
        dto.setFormCode("F1");
        MdmFormItem item = new MdmFormItem();
        item.setItemCode("I1");
        dto.setItems(List.of(item));
        when(mdmFormService.getFormInfo(any(com.wkclz.micro.form.bean.entity.MdmForm.class))).thenReturn(dto);

        MdmFormInfoReq req = new MdmFormInfoReq();
        req.setId(1L);
        R<MdmFormResp> result = formRest.mdmFormInfo(req);

        assertEquals("F1", result.getData().getFormCode());
        assertEquals("I1", result.getData().getItems().get(0).getItemCode());
    }

    @Test
    void mdmFormInfoShouldConvertWhenItemsAbsent() {
        MdmFormDto dto = new MdmFormDto();
        dto.setFormCode("F1");
        when(mdmFormService.getFormInfo(any(com.wkclz.micro.form.bean.entity.MdmForm.class))).thenReturn(dto);

        MdmFormInfoReq req = new MdmFormInfoReq();
        req.setId(1L);
        R<MdmFormResp> result = formRest.mdmFormInfo(req);

        assertEquals("F1", result.getData().getFormCode());
        verify(formCache, never()).clearCache();
    }

    @Test
    void mdmFormCreateShouldFillItemDefaultsAndClearCache() {
        when(mdmFormService.create(any(MdmFormDto.class))).thenReturn(new com.wkclz.micro.form.bean.entity.MdmForm());

        MdmFormCreateReq.MdmFormItemReq itemReq = new MdmFormCreateReq.MdmFormItemReq();
        MdmFormCreateReq req = new MdmFormCreateReq();
        req.setFormCode("F1");
        req.setItems(List.of(itemReq));

        R<MdmFormResp> result = formRest.mdmFormCreate(req);

        assertNotNull(result.getData());
        verify(formCache).clearCache();
        // parmCheck 默认值：捕获入参断言
        org.mockito.ArgumentCaptor<MdmFormDto> captor = org.mockito.ArgumentCaptor.forClass(MdmFormDto.class);
        verify(mdmFormService).create(captor.capture());
        MdmFormDto passed = captor.getValue();
        assertEquals("F1", passed.getItems().get(0).getFormCode());
        assertEquals(1, passed.getItems().get(0).getClearable());
        assertEquals(99, passed.getItems().get(0).getSort());
    }

    @Test
    void mdmFormCreateShouldKeepExistingItemDefaults() {
        when(mdmFormService.create(any(MdmFormDto.class))).thenReturn(new com.wkclz.micro.form.bean.entity.MdmForm());

        MdmFormCreateReq.MdmFormItemReq itemReq = new MdmFormCreateReq.MdmFormItemReq();
        itemReq.setClearable(0);
        itemReq.setSort(1);
        MdmFormCreateReq req = new MdmFormCreateReq();
        req.setFormCode("F1");
        req.setItems(List.of(itemReq));

        formRest.mdmFormCreate(req);

        org.mockito.ArgumentCaptor<MdmFormDto> captor = org.mockito.ArgumentCaptor.forClass(MdmFormDto.class);
        verify(mdmFormService).create(captor.capture());
        assertEquals(0, captor.getValue().getItems().get(0).getClearable());
        assertEquals(1, captor.getValue().getItems().get(0).getSort());
    }

    @Test
    void mdmFormUpdateShouldClearFormCodeAndClearCache() {
        when(mdmFormService.update(any(MdmFormDto.class))).thenReturn(new com.wkclz.micro.form.bean.entity.MdmForm());

        MdmFormUpdateReq.MdmFormItemReq itemReq = new MdmFormUpdateReq.MdmFormItemReq();
        itemReq.setClearable(0);
        itemReq.setSort(1);
        MdmFormUpdateReq req = new MdmFormUpdateReq();
        req.setId(1L);
        req.setFormCode("FOLD");
        req.setItems(List.of(itemReq));

        formRest.mdmFormUpdate(req);

        org.mockito.ArgumentCaptor<MdmFormDto> captor = org.mockito.ArgumentCaptor.forClass(MdmFormDto.class);
        verify(mdmFormService).update(captor.capture());
        // 修改接口不允许改编码
        assertEquals(null, captor.getValue().getFormCode());
        assertEquals(1, captor.getValue().getItems().size());
        verify(formCache).clearCache();
    }

    @Test
    void mdmFormCreateShouldPropagateNullReq() {
        // 请求体为空时 BeanUtil.cp 返回 null，parmCheck 空分支直接通过并透传至服务层
        R<MdmFormResp> result = formRest.mdmFormCreate(null);

        assertNotNull(result);
        verify(mdmFormService).create(null);
        verify(formCache).clearCache();
    }

    @Test
    void mdmFormRemoveShouldClearCache() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        R<Integer> result = formRest.mdmFormRemove(req);

        assertEquals(1, result.getData());
        verify(mdmFormService).customRemove(any(com.wkclz.micro.form.bean.entity.MdmForm.class));
        verify(formCache).clearCache();
    }

    @Test
    void formDbColumnsShouldDelegate() {
        when(formTableInfoService.getColumnInfos()).thenReturn(List.of(new ColumnQuery()));

        R<List<ColumnQuery>> result = formRest.formDbColumns();

        assertEquals(1, result.getData().size());
    }

}
