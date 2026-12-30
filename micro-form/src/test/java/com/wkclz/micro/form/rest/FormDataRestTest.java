package com.wkclz.micro.form.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.dto.FormDataDto;
import com.wkclz.micro.form.bean.entity.FormData;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.req.DataPageReq;
import com.wkclz.micro.form.bean.req.FormInfoInfoReq;
import com.wkclz.micro.form.bean.resp.DataInfoResp;
import com.wkclz.micro.form.service.FormDataService;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据实例 REST 单元测试：分页（条件透传含 formVersion 映射）/详情（含字段元数据）/删除
 */
@ExtendWith(MockitoExtension.class)
class FormDataRestTest {

    @Mock
    private FormDataService formDataService;

    @InjectMocks
    private FormDataRest formDataRest;

    private FormData data(int formVersion) {
        FormData data = new FormData();
        data.setId(1L);
        data.setFormCode("F1");
        data.setFormVersion(formVersion);
        return data;
    }

    @Test
    void dataPageShouldMapQueryConditions() {
        when(formDataService.getDataPage(any(FormDataDto.class))).thenReturn(
            PageData.of(List.of(data(2)), 1L));

        DataPageReq req = new DataPageReq();
        req.setFormCode("F1");
        req.setVersion(2);
        req.setCreateBy("张三");
        req.setCreateTimeBegin("2026-12-01T00:00:00");
        req.setCreateTimeEnd("2026-12-30T23:59:59");
        req.setCurrent(1L);
        req.setSize(10L);
        R<PageData<DataInfoResp>> result = formDataRest.dataPage(req);

        assertEquals(1, result.getData().getRecords().size());
        assertEquals(2, result.getData().getRecords().get(0).getVersion());

        // 查询条件透传断言：req.version → dto.formVersion
        ArgumentCaptor<FormDataDto> captor = ArgumentCaptor.forClass(FormDataDto.class);
        verify(formDataService).getDataPage(captor.capture());
        assertEquals("F1", captor.getValue().getFormCode());
        assertEquals(2, captor.getValue().getFormVersion());
        assertEquals("张三", captor.getValue().getCreateBy());
        assertEquals("2026-12-01T00:00:00", captor.getValue().getCreateTimeBegin());
        assertEquals("2026-12-30T23:59:59", captor.getValue().getCreateTimeEnd());
    }

    @Test
    void dataInfoShouldCarryFields() {
        when(formDataService.getDataInfo(1L)).thenReturn(new FormDataService.DataDetail(
            data(2), List.of(new FormField())));

        FormInfoInfoReq req = new FormInfoInfoReq();
        req.setId(1L);
        R<DataInfoResp> result = formDataRest.dataInfo(req);

        assertEquals(2, result.getData().getVersion());
        assertEquals(1, result.getData().getFields().size());
    }

    @Test
    void dataRemoveShouldDelegate() {
        when(formDataService.removeData(1L)).thenReturn(1);

        RemoveReq req = new RemoveReq();
        req.setId(1L);
        R<Integer> result = formDataRest.dataRemove(req);

        assertEquals(1, result.getData());
    }

}
