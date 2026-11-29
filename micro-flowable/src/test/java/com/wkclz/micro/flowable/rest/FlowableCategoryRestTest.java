package com.wkclz.micro.flowable.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.entity.FlowableCategory;
import com.wkclz.micro.flowable.bean.entity.FlowableProcessDesign;
import com.wkclz.micro.flowable.bean.req.CategoryCreateReq;
import com.wkclz.micro.flowable.bean.req.CategoryPageReq;
import com.wkclz.micro.flowable.bean.req.CategoryUpdateReq;
import com.wkclz.micro.flowable.bean.resp.CategoryResp;
import com.wkclz.micro.flowable.service.FlowableCategoryService;
import com.wkclz.micro.flowable.service.FlowableProcessDesignService;
import com.wkclz.redis.helper.RedisIdGenerator;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 流程分类 REST 单元测试（mock Service）
 * 覆盖：分页、下拉列表、创建（编码自动生成/重复编码）、修改、删除（默认分类/被引用保护）
 */
@ExtendWith(MockitoExtension.class)
class FlowableCategoryRestTest {

    @Mock
    private RedisIdGenerator redisIdGenerator;
    @Mock
    private FlowableCategoryService categoryService;
    @Mock
    private FlowableProcessDesignService designService;

    @InjectMocks
    private FlowableCategoryRest rest;

    private FlowableCategory category;

    @BeforeEach
    void setUp() {
        category = new FlowableCategory();
        category.setId(1L);
        category.setCategoryCode("CAT_1");
        category.setCategoryName("请假类");
        category.setStatus(1);
    }

    @Test
    void pageShouldConvertRecords() {
        when(categoryService.getCategoryPage(any(FlowableCategory.class))).thenReturn(PageData.of(List.of(category), 1L));

        R<PageData<CategoryResp>> result = rest.page(new CategoryPageReq());

        assertEquals("CAT_1", result.getData().getRecords().get(0).getCategoryCode());
    }

    @Test
    void listShouldReturnEnabledOnly() {
        when(categoryService.getCategoryList(any(FlowableCategory.class))).thenReturn(List.of(category));

        R<List<CategoryResp>> result = rest.list();

        assertEquals(1, result.getData().size());
        // 固定按启用状态查询
        verify(categoryService).getCategoryList(argThat(param -> Integer.valueOf(1).equals(param.getStatus())));
    }

    @Test
    void createShouldThrowWhenCodeExists() {
        when(categoryService.selectByEntity(any(FlowableCategory.class))).thenReturn(List.of(category));
        CategoryCreateReq req = new CategoryCreateReq();
        req.setCategoryCode("CAT_1");
        req.setCategoryName("重复分类");

        assertThrows(ValidationException.class, () -> rest.create(req));
    }

    @Test
    void createShouldAutoGenerateCodeWhenBlank() {
        when(categoryService.selectByEntity(any(FlowableCategory.class))).thenReturn(List.of());
        when(redisIdGenerator.generateIdWithPrefix(FlowableConstants.CATEGORY_CODE_PREFIX)).thenReturn("flow_cat_1");
        when(categoryService.insert(any(FlowableCategory.class))).thenAnswer(inv -> {
            FlowableCategory arg = inv.getArgument(0);
            arg.setId(2L);
            return 1;
        });
        CategoryCreateReq req = new CategoryCreateReq();
        req.setCategoryName("新分类");

        R<CategoryResp> result = rest.create(req);

        assertEquals("flow_cat_1", result.getData().getCategoryCode());
        verify(categoryService).insert(argThat(c -> "flow_cat_1".equals(c.getCategoryCode())
                && Integer.valueOf(1).equals(c.getStatus())));
    }

    @Test
    void createShouldUseGivenCode() {
        when(categoryService.selectByEntity(any(FlowableCategory.class))).thenReturn(List.of());
        when(categoryService.insert(any(FlowableCategory.class))).thenReturn(1);
        CategoryCreateReq req = new CategoryCreateReq();
        req.setCategoryCode("CAT_9");
        req.setCategoryName("指定编码");

        assertEquals("CAT_9", rest.create(req).getData().getCategoryCode());
    }

    @Test
    void updateShouldThrowWhenMissing() {
        when(categoryService.selectById(9L)).thenReturn(null);
        CategoryUpdateReq req = new CategoryUpdateReq();
        req.setId(9L);

        assertThrows(ValidationException.class, () -> rest.update(req));
    }

    @Test
    void updateShouldCopyFieldsWithVersion() {
        when(categoryService.selectById(1L)).thenReturn(category);
        when(categoryService.updateByIdSelective(any(FlowableCategory.class))).thenReturn(1);
        CategoryUpdateReq req = new CategoryUpdateReq();
        req.setId(1L);
        req.setCategoryName("改名");
        req.setStatus(0);
        req.setSort(5);
        req.setRemark("备注");
        req.setVersion(2);

        assertEquals(1, rest.update(req).getData());
        verify(categoryService).updateByIdSelective(argThat(u ->
                "改名".equals(u.getCategoryName())
                        && Integer.valueOf(2).equals(u.getVersion())
                        && "备注".equals(u.getRemark())));
    }

    @Test
    void removeShouldThrowWhenMissing() {
        when(categoryService.selectById(9L)).thenReturn(null);
        RemoveReq req = new RemoveReq();
        req.setId(9L);

        assertThrows(ValidationException.class, () -> rest.remove(req));
    }

    @Test
    void removeShouldThrowWhenDefaultCategory() {
        FlowableCategory defaultCategory = new FlowableCategory();
        defaultCategory.setCategoryCode("default");
        when(categoryService.selectById(1L)).thenReturn(defaultCategory);
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        assertThrows(ValidationException.class, () -> rest.remove(req));
    }

    @Test
    void removeShouldThrowWhenReferencedByDesign() {
        when(categoryService.selectById(1L)).thenReturn(category);
        when(designService.selectByEntity(any(FlowableProcessDesign.class))).thenReturn(List.of(new FlowableProcessDesign()));
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        assertThrows(ValidationException.class, () -> rest.remove(req));
    }

    @Test
    void removeShouldDeleteWhenNotReferenced() {
        when(categoryService.selectById(1L)).thenReturn(category);
        when(designService.selectByEntity(any(FlowableProcessDesign.class))).thenReturn(List.of());
        when(categoryService.deleteById(any(FlowableCategory.class))).thenReturn(1);
        RemoveReq req = new RemoveReq();
        req.setId(1L);

        assertEquals(1, rest.remove(req).getData());
        verify(categoryService).deleteById(any(FlowableCategory.class));
    }
}
