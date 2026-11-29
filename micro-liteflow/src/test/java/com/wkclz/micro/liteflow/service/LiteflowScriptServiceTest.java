package com.wkclz.micro.liteflow.service;

import com.github.pagehelper.Page;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.liteflow.bean.entity.LiteflowScript;
import com.wkclz.micro.liteflow.mapper.LiteflowScriptMapper;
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
 * 脚本服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 * 覆盖：分页查询、创建落库、修改（记录不存在/正常合并）、查重放行
 */
@ExtendWith(MockitoExtension.class)
class LiteflowScriptServiceTest {

    @Mock
    private LiteflowScriptMapper mapper;

    private LiteflowScriptService service;

    @BeforeEach
    void setUp() {
        service = new LiteflowScriptService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void pageShouldReturnPageDataFromMapper() {
        LiteflowScript entity = new LiteflowScript();
        entity.setCurrent(1L);
        entity.setSize(10L);
        Page<LiteflowScript> page = new Page<>();
        page.add(new LiteflowScript());
        page.setTotal(1L);
        when(mapper.getLiteflowScriptList4Page(any(LiteflowScript.class))).thenReturn(page);

        var result = service.getLiteflowScriptPage(entity);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        verify(mapper).getLiteflowScriptList4Page(entity);
    }

    @Test
    void createShouldInsertAndReturnEntity() {
        LiteflowScript entity = new LiteflowScript();
        entity.setScriptId("S1");
        when(mapper.insert(any(LiteflowScript.class))).thenReturn(1);

        LiteflowScript result = service.create(entity);

        assertSame(entity, result);
        verify(mapper).insert(entity);
    }

    @Test
    void updateShouldThrowWhenRecordNotExist() {
        LiteflowScript entity = new LiteflowScript();
        entity.setId(9L);
        when(mapper.selectById(9L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(entity));

        assertEquals(ResultCode.RECORD_NOT_EXIST.getCode(), ex.getCode());
    }

    @Test
    void updateShouldMergeIntoOldEntityAndSelectiveUpdate() {
        LiteflowScript old = new LiteflowScript();
        old.setId(1L);
        old.setScriptId("S0");
        old.setVersion(3);
        LiteflowScript entity = new LiteflowScript();
        entity.setId(1L);
        entity.setScriptId("S1");
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(any(LiteflowScript.class))).thenReturn(1);

        LiteflowScript result = service.update(entity);

        assertSame(old, result);
        assertEquals("S1", result.getScriptId());
        verify(mapper).updateByIdSelective(old);
    }

}
