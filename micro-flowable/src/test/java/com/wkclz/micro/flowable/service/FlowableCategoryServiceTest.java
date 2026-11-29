package com.wkclz.micro.flowable.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.micro.flowable.bean.entity.FlowableCategory;
import com.wkclz.micro.flowable.mapper.FlowableCategoryMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;

/**
 * 流程分类服务单元测试（纯 Mockito）
 * 覆盖：分页查询（PageHelper Page 包装）、下拉列表
 */
@ExtendWith(MockitoExtension.class)
class FlowableCategoryServiceTest {

    @Mock
    private FlowableCategoryMapper mapper;

    private FlowableCategoryService service;

    @BeforeEach
    void setUp() {
        // BaseService 泛型 mapper 字段 @InjectMocks 注入不了，手动反射注入
        service = new FlowableCategoryService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getCategoryPageShouldWrapPageHelperPage() {
        FlowableCategory row = new FlowableCategory();
        Page<FlowableCategory> page = new Page<>();
        page.add(row);
        page.setTotal(1);
        doReturn(page).when(mapper).getCategoryPage(any(FlowableCategory.class));

        PageData<FlowableCategory> data = service.getCategoryPage(new FlowableCategory());

        assertEquals(1, data.getRecords().size());
        assertSame(row, data.getRecords().get(0));
        assertEquals(1L, data.getTotal());
        verify(mapper).getCategoryPage(any(FlowableCategory.class));
    }

    @Test
    void getCategoryListShouldDelegateToMapper() {
        FlowableCategory row = new FlowableCategory();
        whenList(List.of(row));

        List<FlowableCategory> list = service.getCategoryList(new FlowableCategory());

        assertEquals(1, list.size());
        assertSame(row, list.get(0));
    }

    private void whenList(List<FlowableCategory> result) {
        doReturn(result).when(mapper).getCategoryList(any(FlowableCategory.class));
    }
}
