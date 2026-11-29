package com.wkclz.micro.fun.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.fun.bean.dto.FunCategoryDto;
import com.wkclz.micro.fun.bean.entity.FunCategory;
import com.wkclz.micro.fun.bean.req.FunCategoryCreateReq;
import com.wkclz.micro.fun.bean.req.FunCategoryInfoReq;
import com.wkclz.micro.fun.bean.req.FunCategoryListReq;
import com.wkclz.micro.fun.bean.req.FunCategoryUpdateReq;
import com.wkclz.micro.fun.bean.resp.FunCategoryResp;
import com.wkclz.micro.fun.bean.resp.FunCategoryTreeResp;
import com.wkclz.micro.fun.service.FunCategoryService;
import com.wkclz.web.bean.RemoveReq;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 函数分类 REST 层单元测试：@Mock Service，验证参数转发、默认值填充与 Resp 组装
 */
@ExtendWith(MockitoExtension.class)
class FunCategoryRestTest {

    @Mock
    private FunCategoryService funCategoryService;

    @InjectMocks
    private FunCategoryRest rest;

    private FunCategory category(Long id, String code, String name) {
        FunCategory entity = new FunCategory();
        entity.setId(id);
        entity.setCategoryCode(code);
        entity.setCategoryName(name);
        return entity;
    }

    @Test
    void funCategoryListShouldReturnRespList() {
        when(funCategoryService.getFunCategoryList(any(FunCategory.class)))
            .thenReturn(List.of(category(1L, "C1", "分类1")));
        R<List<FunCategoryResp>> r = rest.funCategoryList(new FunCategoryListReq());
        assertEquals(200, r.getCode());
        assertEquals("C1", r.getData().get(0).getCategoryCode());
    }

    @Test
    void funCategoryTreeShouldReturnTreeResp() {
        FunCategoryDto dto = new FunCategoryDto();
        dto.setCategoryCode("C1");
        dto.setChildren(List.of());
        when(funCategoryService.getFunCategoryTree(any(FunCategory.class))).thenReturn(List.of(dto));
        R<List<FunCategoryTreeResp>> r = rest.funCategoryTree(new FunCategoryListReq());
        assertEquals(200, r.getCode());
        assertEquals("C1", r.getData().get(0).getCategoryCode());
    }

    @Test
    void funCategoryInfoShouldReturnRespWhenFound() {
        when(funCategoryService.selectById(1L)).thenReturn(category(1L, "C1", "分类1"));
        FunCategoryInfoReq req = new FunCategoryInfoReq();
        req.setId(1L);
        R<FunCategoryResp> r = rest.funCategoryInfo(req);
        assertEquals(200, r.getCode());
        assertEquals("C1", r.getData().getCategoryCode());
    }

    @Test
    void funCategoryInfoShouldReturnErrorWhenMissing() {
        when(funCategoryService.selectById(2L)).thenReturn(null);
        FunCategoryInfoReq req = new FunCategoryInfoReq();
        req.setId(2L);
        R<FunCategoryResp> r = rest.funCategoryInfo(req);
        assertNotEquals(200, r.getCode());
        assertNotNull(r.getMsg());
    }

    @Test
    void funCategoryCreateShouldApplyDefaults() {
        when(funCategoryService.create(any(FunCategory.class))).thenAnswer(inv -> inv.getArgument(0));
        FunCategoryCreateReq req = new FunCategoryCreateReq();
        req.setPcode("0");
        req.setCategoryName("新分类");
        R<FunCategoryResp> r = rest.funCategoryCreate(req);
        assertEquals(200, r.getCode());
        ArgumentCaptor<FunCategory> captor = ArgumentCaptor.forClass(FunCategory.class);
        verify(funCategoryService).create(captor.capture());
        assertEquals(99, captor.getValue().getSort());
        assertEquals(1, captor.getValue().getVisible());
    }

    @Test
    void funCategoryCreateShouldKeepProvidedValues() {
        when(funCategoryService.create(any(FunCategory.class))).thenAnswer(inv -> inv.getArgument(0));
        FunCategoryCreateReq req = new FunCategoryCreateReq();
        req.setPcode("0");
        req.setCategoryName("新分类");
        req.setSort(5);
        req.setVisible(0);
        rest.funCategoryCreate(req);
        ArgumentCaptor<FunCategory> captor = ArgumentCaptor.forClass(FunCategory.class);
        verify(funCategoryService).create(captor.capture());
        assertEquals(5, captor.getValue().getSort());
        assertEquals(0, captor.getValue().getVisible());
    }

    @Test
    void funCategoryUpdateShouldApplyDefaults() {
        when(funCategoryService.update(any(FunCategory.class))).thenAnswer(inv -> inv.getArgument(0));
        FunCategoryUpdateReq req = new FunCategoryUpdateReq();
        req.setId(1L);
        req.setPcode("0");
        req.setCategoryName("改名");
        R<FunCategoryResp> r = rest.funCategoryUpdate(req);
        assertEquals(200, r.getCode());
        ArgumentCaptor<FunCategory> captor = ArgumentCaptor.forClass(FunCategory.class);
        verify(funCategoryService).update(captor.capture());
        assertEquals(99, captor.getValue().getSort());
        assertEquals(1, captor.getValue().getVisible());
        assertEquals(1L, captor.getValue().getId());
    }

    @Test
    void funCategoryRemoveShouldDelegate() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);
        when(funCategoryService.customDelete(any(FunCategory.class))).thenReturn(1);
        R<Integer> r = rest.funCategoryRemove(req);
        assertEquals(200, r.getCode());
        assertEquals(1, r.getData());
        ArgumentCaptor<FunCategory> captor = ArgumentCaptor.forClass(FunCategory.class);
        verify(funCategoryService).customDelete(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

    @Test
    void funCategoryOptionsShouldReturnTree() {
        FunCategoryDto dto = new FunCategoryDto();
        dto.setCategoryCode("C1");
        dto.setVisible(1);
        when(funCategoryService.getFunCategoryOptions(any(FunCategory.class))).thenReturn(List.of(dto));
        R<List<FunCategoryTreeResp>> r = rest.funCategoryOptions();
        assertEquals(200, r.getCode());
        assertEquals("C1", r.getData().get(0).getCategoryCode());
    }
}
