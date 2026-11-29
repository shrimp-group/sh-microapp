package com.wkclz.micro.form.service;

import com.wkclz.mybatis.bean.ColumnQuery;
import com.wkclz.mybatis.service.TableInfoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 数据库字段信息服务单元测试：下划线转驼峰、合法数据类型映射、非法类型跳过
 */
@ExtendWith(MockitoExtension.class)
class FormTableInfoServiceTest {

    @Mock
    private TableInfoService tableInfoService;

    private FormTableInfoService formTableInfoService;

    @BeforeEach
    void setUp() {
        formTableInfoService = new FormTableInfoService();
        ReflectionTestUtils.setField(formTableInfoService, "tableInfoService", tableInfoService);
    }

    @Test
    void getColumnInfosShouldCamelizeAndMapDataType() {
        ColumnQuery valid = new ColumnQuery();
        valid.setColumnName("user_name");
        valid.setDataType("VARCHAR");
        ColumnQuery unknown = new ColumnQuery();
        unknown.setColumnName("order_id");
        unknown.setDataType("unknown_type");
        when(tableInfoService.getColumnInfos4Options(any(ColumnQuery.class))).thenReturn(List.of(valid, unknown));

        List<ColumnQuery> infos = formTableInfoService.getColumnInfos();

        assertEquals(2, infos.size());
        assertEquals("userName", infos.get(0).getColumnName());
        assertEquals("String", infos.get(0).getJavaType());
        assertEquals("string", infos.get(0).getTsType());
        assertEquals("TEXT", infos.get(0).getInputType());
        // 非法数据类型：仅驼峰转换，不映射类型
        assertEquals("orderId", infos.get(1).getColumnName());
        assertEquals("unknown_type", infos.get(1).getDataType());
        assertNull(infos.get(1).getJavaType());
    }

}
