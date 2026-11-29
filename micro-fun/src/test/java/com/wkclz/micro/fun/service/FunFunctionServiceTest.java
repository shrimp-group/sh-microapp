package com.wkclz.micro.fun.service;

import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.fun.bean.dto.FunFunctionDto;
import com.wkclz.micro.fun.bean.entity.FunFunction;
import com.wkclz.micro.fun.mapper.FunFunctionMapper;
import com.github.pagehelper.Page;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 函数体服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖分页（PageHelper Page 强转）、按编码查询、唯一性校验与增改分支
 */
class FunFunctionServiceTest {

    private FunFunctionMapper mapper;
    private FunFunctionService service;

    @BeforeEach
    void setUp() {
        mapper = mock(FunFunctionMapper.class);
        service = new FunFunctionService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    private FunFunction function(Long id, String funCode) {
        FunFunction entity = new FunFunction();
        entity.setId(id);
        entity.setFunCode(funCode);
        entity.setFunName("函数-" + funCode);
        return entity;
    }

    @Test
    void getFunctionPageShouldWrapPageHelperResult() {
        // PageQuery.page 会把查询结果强转 PageHelper Page，mock 必须返回 Page 实例
        Page<FunFunctionDto> page = new Page<>();
        FunFunctionDto d1 = new FunFunctionDto();
        d1.setFunCode("f1");
        FunFunctionDto d2 = new FunFunctionDto();
        d2.setFunCode("f2");
        page.addAll(List.of(d1, d2));
        page.setTotal(2L);
        when(mapper.getFunctionList(any(FunFunctionDto.class))).thenReturn(page);

        PageData<FunFunctionDto> data = service.getFunctionPage(new FunFunctionDto());

        assertEquals(2L, data.getTotal());
        assertEquals(2, data.getRecords().size());
    }

    @Test
    void getFunctionShouldReturnNullWhenCodeBlank() {
        assertNull(service.getFunction(null));
        assertNull(service.getFunction(" "));
    }

    @Test
    void getFunctionShouldReturnNullWhenMissing() {
        when(mapper.selectOneByEntity(any(FunFunction.class))).thenReturn(null);
        assertNull(service.getFunction("f1"));
    }

    @Test
    void getFunctionShouldReturnFunction() {
        FunFunction found = function(1L, "f1");
        when(mapper.selectOneByEntity(any(FunFunction.class))).thenReturn(found);
        assertSame(found, service.getFunction("f1"));
    }

    @Test
    void createShouldInsertWhenNoDuplicate() {
        FunFunction entity = function(null, "f1");
        when(mapper.selectOneByEntity(any(FunFunction.class))).thenReturn(null);
        when(mapper.insert(entity)).thenReturn(1);

        assertSame(entity, service.create(entity));
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldThrowWhenCodeDuplicated() {
        FunFunction entity = function(null, "f1");
        when(mapper.selectOneByEntity(any(FunFunction.class))).thenReturn(function(2L, "f1"));

        assertThrows(ValidationException.class, () -> service.create(entity));
    }

    @Test
    void createShouldPassWhenDuplicateIsSelf() {
        // 唯一记录为自身（id 一致），放行插入
        FunFunction entity = function(1L, "f1");
        when(mapper.selectOneByEntity(any(FunFunction.class))).thenReturn(function(1L, "f1"));
        when(mapper.insert(entity)).thenReturn(1);

        assertSame(entity, service.create(entity));
    }

    @Test
    void updateShouldThrowWhenRecordNotExist() {
        FunFunction entity = function(1L, "f1");
        when(mapper.selectOneByEntity(any(FunFunction.class))).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.update(entity));
    }

    @Test
    void updateShouldCopyAndSelectiveUpdate() {
        FunFunction entity = function(1L, "f1");
        entity.setFunName("新名");
        FunFunction old = function(1L, "f1");
        old.setFunName("旧名");
        when(mapper.selectOneByEntity(any(FunFunction.class))).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(FunFunction.class))).thenReturn(1);

        FunFunction result = service.update(entity);

        assertEquals("新名", result.getFunName());
        verify(mapper).updateByIdSelective(old);
    }

    @Test
    void getFunctionOptionShouldDelegateToMapper() {
        FunFunctionDto dto = new FunFunctionDto();
        List<FunFunctionDto> options = List.of(new FunFunctionDto());
        when(mapper.getFunctionOption(dto)).thenReturn(options);

        assertSame(options, service.getFunctionOption(dto));
    }
}
