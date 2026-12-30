package com.wkclz.micro.form.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.req.FieldListReq;
import com.wkclz.micro.form.bean.req.FieldSaveReq;
import com.wkclz.micro.form.service.FormFieldService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 字段设计 REST 单元测试：按版本查询/整版保存
 */
@ExtendWith(MockitoExtension.class)
class FormFieldRestTest {

    @Mock
    private FormFieldService formFieldService;

    @InjectMocks
    private FormFieldRest formFieldRest;

    private FormField field(String fieldCode) {
        FormField field = new FormField();
        field.setFieldCode(fieldCode);
        return field;
    }

    @Test
    void fieldListShouldReturnArray() {
        when(formFieldService.getFields("F1", 1)).thenReturn(List.of(field("userName")));

        FieldListReq req = new FieldListReq();
        req.setFormCode("F1");
        req.setVersion(1);
        R<List<FormField>> result = formFieldRest.fieldList(req);

        assertEquals(1, result.getData().size());
        assertEquals("userName", result.getData().get(0).getFieldCode());
    }

    @Test
    void fieldSaveShouldReturnFieldCount() {
        List<FormField> fields = List.of(field("userName"));
        when(formFieldService.saveFields("F1", 1, fields)).thenReturn(fields);

        FieldSaveReq req = new FieldSaveReq();
        req.setFormCode("F1");
        req.setVersion(1);
        req.setFields(fields);
        R<Integer> result = formFieldRest.fieldSave(req);

        assertEquals(1, result.getData());
        verify(formFieldService).saveFields("F1", 1, fields);
    }

}
