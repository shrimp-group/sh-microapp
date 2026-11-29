package com.wkclz.micro.fun.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.fun.bean.dto.FunFunctionDto;
import com.wkclz.micro.fun.bean.entity.FunFunction;
import com.wkclz.micro.fun.bean.req.FunFunctionCreateReq;
import com.wkclz.micro.fun.bean.req.FunFunctionInfoReq;
import com.wkclz.micro.fun.bean.req.FunFunctionPageReq;
import com.wkclz.micro.fun.bean.req.FunFunctionTestReq;
import com.wkclz.micro.fun.bean.req.FunFunctionUpdateReq;
import com.wkclz.micro.fun.bean.resp.FunFunctionPageResp;
import com.wkclz.micro.fun.bean.resp.FunFunctionResp;
import com.wkclz.micro.fun.engine.ScriptEngine;
import com.wkclz.micro.fun.engine.ScriptService;
import com.wkclz.micro.fun.service.FunFunctionService;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 函数体 REST 层单元测试：@Mock Service/ScriptService，验证参数转发、默认值填充与 Resp 组装
 */
@ExtendWith(MockitoExtension.class)
class FunFunctionRestTest {

    @Mock
    private ScriptService scriptService;

    @Mock
    private FunFunctionService funFunctionService;

    @InjectMocks
    private FunFunctionRest rest;

    private FunFunction function(Long id, String funCode) {
        FunFunction entity = new FunFunction();
        entity.setId(id);
        entity.setFunCode(funCode);
        entity.setFunName("函数-" + funCode);
        return entity;
    }

    @Test
    void funFunctionPageShouldReturnPageResp() {
        FunFunctionDto dto = new FunFunctionDto();
        dto.setFunCode("f1");
        PageData<FunFunctionDto> pageData = PageData.of(List.of(dto), 1L, 1L, 10L);
        when(funFunctionService.getFunctionPage(any(FunFunctionDto.class))).thenReturn(pageData);

        R<PageData<FunFunctionPageResp>> r = rest.funFunctionPage(new FunFunctionPageReq());

        assertEquals(200, r.getCode());
        assertEquals(1L, r.getData().getTotal());
        assertEquals("f1", r.getData().getRecords().get(0).getFunCode());
    }

    @Test
    void funFunctionInfoShouldReturnRespWhenFound() {
        when(funFunctionService.selectById(1L)).thenReturn(function(1L, "f1"));
        FunFunctionInfoReq req = new FunFunctionInfoReq();
        req.setId(1L);
        R<FunFunctionResp> r = rest.funFunctionInfo(req);
        assertEquals(200, r.getCode());
        assertEquals("f1", r.getData().getFunCode());
    }

    @Test
    void funFunctionInfoShouldReturnErrorWhenMissing() {
        when(funFunctionService.selectById(2L)).thenReturn(null);
        FunFunctionInfoReq req = new FunFunctionInfoReq();
        req.setId(2L);
        R<FunFunctionResp> r = rest.funFunctionInfo(req);
        assertNotEquals(200, r.getCode());
    }

    @Test
    void funFunctionCreateShouldApplyDefaults() {
        when(funFunctionService.create(any(FunFunction.class))).thenAnswer(inv -> inv.getArgument(0));
        FunFunctionCreateReq req = new FunFunctionCreateReq();
        req.setCategoryCode("C1");
        req.setFunCode("f1");
        req.setFunName("函数1");
        req.setFunLanguage("JavaScript");
        req.setFunBody("return param;");
        req.setFunReturn("String");
        R<FunFunctionResp> r = rest.funFunctionCreate(req);
        assertEquals(200, r.getCode());
        ArgumentCaptor<FunFunction> captor = ArgumentCaptor.forClass(FunFunction.class);
        verify(funFunctionService).create(captor.capture());
        assertEquals(1, captor.getValue().getVisible());
        assertEquals(0, captor.getValue().getDefaultFlag());
        assertEquals(99, captor.getValue().getSort());
    }

    @Test
    void funFunctionCreateShouldKeepProvidedValues() {
        when(funFunctionService.create(any(FunFunction.class))).thenAnswer(inv -> inv.getArgument(0));
        FunFunctionCreateReq req = new FunFunctionCreateReq();
        req.setCategoryCode("C1");
        req.setFunCode("f1");
        req.setFunName("函数1");
        req.setFunLanguage("JavaScript");
        req.setFunBody("return param;");
        req.setFunReturn("String");
        req.setVisible(0);
        req.setDefaultFlag(1);
        req.setSort(3);
        rest.funFunctionCreate(req);
        ArgumentCaptor<FunFunction> captor = ArgumentCaptor.forClass(FunFunction.class);
        verify(funFunctionService).create(captor.capture());
        assertEquals(0, captor.getValue().getVisible());
        assertEquals(1, captor.getValue().getDefaultFlag());
        assertEquals(3, captor.getValue().getSort());
    }

    @Test
    void funFunctionUpdateShouldApplyDefaults() {
        when(funFunctionService.update(any(FunFunction.class))).thenAnswer(inv -> inv.getArgument(0));
        FunFunctionUpdateReq req = new FunFunctionUpdateReq();
        req.setId(1L);
        req.setCategoryCode("C1");
        req.setFunCode("f1");
        req.setFunName("函数1");
        req.setFunLanguage("JavaScript");
        req.setFunBody("return param;");
        req.setFunReturn("String");
        R<FunFunctionResp> r = rest.funFunctionUpdate(req);
        assertEquals(200, r.getCode());
        ArgumentCaptor<FunFunction> captor = ArgumentCaptor.forClass(FunFunction.class);
        verify(funFunctionService).update(captor.capture());
        assertEquals(1, captor.getValue().getVisible());
        assertEquals(0, captor.getValue().getDefaultFlag());
        assertEquals(99, captor.getValue().getSort());
    }

    @Test
    void funFunctionRemoveShouldDelegate() {
        RemoveReq req = new RemoveReq();
        req.setId(1L);
        when(funFunctionService.deleteById(any(FunFunction.class))).thenReturn(1);
        R<Integer> r = rest.funFunctionRemove(req);
        assertEquals(200, r.getCode());
        assertEquals(1, r.getData());
        ArgumentCaptor<FunFunction> captor = ArgumentCaptor.forClass(FunFunction.class);
        verify(funFunctionService).deleteById(captor.capture());
        assertEquals(1L, captor.getValue().getId());
    }

    @Test
    void funFunctionOptionsShouldReturnRespList() {
        FunFunctionDto dto = new FunFunctionDto();
        dto.setFunCode("f1");
        when(funFunctionService.getFunctionOption(any(FunFunctionDto.class))).thenReturn(List.of(dto));
        R<List<FunFunctionPageResp>> r = rest.funFunctionOptions(new FunFunctionPageReq());
        assertEquals(200, r.getCode());
        assertEquals("f1", r.getData().get(0).getFunCode());
    }

    @Test
    void funFunctionTestShouldExecuteEngine() {
        FunFunctionTestReq req = new FunFunctionTestReq();
        req.setFunCode("f1");
        req.setFunName("函数1");
        req.setFunLanguage("JavaScript");
        req.setFunBody("return param;");
        req.setFunReturn("String");
        req.setParam("p1");
        ScriptEngine engine = mock(ScriptEngine.class);
        when(scriptService.getEngineTest(any(FunFunction.class))).thenReturn(engine);
        when(engine.exec("p1")).thenReturn("result");

        R<Object> r = rest.funFunctionTest(req);

        assertEquals(200, r.getCode());
        assertEquals("result", r.getData());
    }
}
