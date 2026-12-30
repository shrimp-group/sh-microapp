package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.form.bean.dto.FormCacheDto;
import com.wkclz.micro.form.bean.entity.FormInfo;
import com.wkclz.micro.form.bean.req.CommonFormDetailReq;
import com.wkclz.micro.form.bean.req.CommonFormPageReq;
import com.wkclz.micro.form.bean.req.DataSubmitReq;
import com.wkclz.micro.form.bean.resp.CommonFormDetailResp;
import com.wkclz.micro.form.bean.resp.FormInfoResp;
import com.wkclz.micro.form.cache.FormCache;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.service.FormDataService;
import com.wkclz.micro.form.service.FormInfoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 通用表单 REST 单元测试：启用中分页/渲染定义（停用与未发布拒绝）/数据提交
 */
@ExtendWith(MockitoExtension.class)
class CommonFormRestTest {

    @Mock
    private FormCache formCache;
    @Mock
    private FormInfoService formInfoService;
    @Mock
    private FormDataService formDataService;

    @InjectMocks
    private CommonFormRest commonFormRest;

    private FormInfo form() {
        FormInfo form = new FormInfo();
        form.setId(1L);
        form.setFormCode("F1");
        form.setFormName("表单");
        form.setFormStatus("ENABLED");
        return form;
    }

    private FormCacheDto cacheDto() {
        FormCacheDto dto = new FormCacheDto();
        dto.setVersion(2);
        dto.setFields(List.of(new FormField()));
        return dto;
    }

    @Test
    void commonFormPageShouldReturnEnabledForms() {
        when(formInfoService.getEnabledFormPage(any(FormInfo.class))).thenReturn(PageData.of(List.of(form()), 1L));

        R<PageData<FormInfoResp>> result = commonFormRest.commonFormPage(new CommonFormPageReq());

        assertEquals(1, result.getData().getRecords().size());
    }

    @Test
    void commonFormDetailShouldThrowWhenNoPublishedVersion() {
        when(formInfoService.getEnabledForm("F1")).thenReturn(form());
        when(formCache.getPublishedForm("F1")).thenReturn(null);

        CommonFormDetailReq req = new CommonFormDetailReq();
        req.setFormCode("F1");
        ValidationException ex = assertThrows(ValidationException.class, () -> commonFormRest.commonFormDetail(req));
        assertEquals("表单暂无已发布版本: F1", ex.getMessage());
    }

    @Test
    void commonFormDetailShouldReturnPublishedVersionWithFields() {
        when(formInfoService.getEnabledForm("F1")).thenReturn(form());
        when(formCache.getPublishedForm("F1")).thenReturn(cacheDto());

        CommonFormDetailReq req = new CommonFormDetailReq();
        req.setFormCode("F1");
        R<CommonFormDetailResp> result = commonFormRest.commonFormDetail(req);

        assertEquals("F1", result.getData().getFormCode());
        assertEquals("表单", result.getData().getFormName());
        assertEquals(2, result.getData().getVersion());
        assertEquals(1, result.getData().getFields().size());
    }

    @Test
    void commonFormDataSubmitShouldDelegateAndReturnId() {
        when(formDataService.submit("F1", Map.of("userName", "张三"))).thenReturn(100L);

        DataSubmitReq req = new DataSubmitReq();
        req.setFormCode("F1");
        req.setData(Map.of("userName", "张三"));
        R<Long> result = commonFormRest.commonFormDataSubmit(req);

        assertEquals(100L, result.getData());
        verify(formDataService).submit("F1", Map.of("userName", "张三"));
    }

}
