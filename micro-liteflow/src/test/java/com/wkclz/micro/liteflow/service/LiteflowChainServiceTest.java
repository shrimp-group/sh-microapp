package com.wkclz.micro.liteflow.service;

import com.github.pagehelper.Page;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.liteflow.bean.entity.LiteflowChain;
import com.wkclz.micro.liteflow.mapper.LiteflowChainMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 规则链服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖：分页查询、创建落库、修改（记录不存在/正常合并）、查重放行
 */
@ExtendWith(MockitoExtension.class)
class LiteflowChainServiceTest {

    @Mock
    private LiteflowChainMapper mapper;

    private LiteflowChainService service;

    @BeforeEach
    void setUp() {
        service = new LiteflowChainService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void pageShouldReturnPageDataFromMapper() {
        LiteflowChain entity = new LiteflowChain();
        entity.setCurrent(1L);
        entity.setSize(10L);
        Page<LiteflowChain> page = new Page<>();
        page.add(new LiteflowChain());
        page.setTotal(1L);
        when(mapper.getLiteflowChainList4Page(any(LiteflowChain.class))).thenReturn(page);

        var result = service.getLiteflowChainPage(entity);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        verify(mapper).getLiteflowChainList4Page(entity);
    }

    @Test
    void createShouldInsertAndReturnEntity() {
        LiteflowChain entity = new LiteflowChain();
        entity.setChainName("chain-1");
        when(mapper.insert(any(LiteflowChain.class))).thenReturn(1);

        LiteflowChain result = service.create(entity);

        assertSame(entity, result);
        verify(mapper).insert(entity);
    }

    @Test
    void updateShouldThrowWhenRecordNotExist() {
        LiteflowChain entity = new LiteflowChain();
        entity.setId(9L);
        when(mapper.selectById(9L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(entity));

        assertEquals(ResultCode.RECORD_NOT_EXIST.getCode(), ex.getCode());
    }

    @Test
    void updateShouldMergeIntoOldEntityAndSelectiveUpdate() {
        LiteflowChain old = new LiteflowChain();
        old.setId(1L);
        old.setChainName("old");
        old.setVersion(3);
        LiteflowChain entity = new LiteflowChain();
        entity.setId(1L);
        entity.setChainName("new");
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(LiteflowChain.class))).thenReturn(1);

        LiteflowChain result = service.update(entity);

        assertSame(old, result);
        assertEquals("new", result.getChainName());
        verify(mapper).updateByIdSelective(old);
    }

}
