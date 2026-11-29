package com.wkclz.micro.audit.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.audit.bean.entity.MdmChangeLog;
import com.wkclz.micro.audit.mapper.MdmChangeLogMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 变更记录服务单元测试（纯 Mockito，BaseService 泛型 mapper 字段手动注入）
 * 覆盖：分页查询、创建、更新（存在/不存在）
 */
@ExtendWith(MockitoExtension.class)
class MdmChangeLogServiceTest {

    @Mock
    private MdmChangeLogMapper mapper;

    private MdmChangeLogService service;

    @BeforeEach
    void setUp() {
        service = new MdmChangeLogService();
        // BaseService 泛型 mapper 字段无法被 @InjectMocks 注入，手动反射注入
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getChangeLogPageShouldReturnPageData() {
        MdmChangeLog record = new MdmChangeLog();
        record.setId(1L);
        record.setBatchNo("B1");
        Page<MdmChangeLog> listPage = new Page<>(1, 10);
        listPage.addAll(List.of(record));
        listPage.setTotal(1);
        when(mapper.getChangeLogList(any(MdmChangeLog.class))).thenReturn(listPage);

        MdmChangeLog param = new MdmChangeLog();
        param.setCurrent(1L);
        param.setSize(10L);
        PageData<MdmChangeLog> page = service.getChangeLogPage(param);

        assertEquals(1, page.getRecords().size());
        assertEquals(1L, page.getTotal());
        assertEquals("B1", page.getRecords().get(0).getBatchNo());
        verify(mapper).getChangeLogList(param);
    }

    @Test
    void createShouldDuplicateCheckAndInsert() {
        MdmChangeLog entity = new MdmChangeLog();
        entity.setBatchNo("B1");
        when(mapper.insert(entity)).thenReturn(1);

        MdmChangeLog result = service.create(entity);

        assertNotNull(result);
        assertSame(entity, result);
        verify(mapper).insert(entity);
    }

    @Test
    void updateShouldThrowWhenRecordNotExist() {
        MdmChangeLog entity = new MdmChangeLog();
        entity.setId(99L);
        when(mapper.selectById(99L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(entity));
        assertEquals("Record Not Found", ex.getMessage());
    }

    @Test
    void updateShouldMergeNonNullFieldsIntoOldEntity() {
        MdmChangeLog entity = new MdmChangeLog();
        entity.setId(1L);
        entity.setBatchNo("B2");
        entity.setOperateType("DELETE");

        MdmChangeLog old = new MdmChangeLog();
        old.setId(1L);
        old.setBatchNo("B1");
        old.setTableName("mdm_change_log");
        old.setOperateType("UPDATE");
        old.setVersion(3);
        when(mapper.selectById(1L)).thenReturn(old);
        when(mapper.updateByIdSelective(old)).thenReturn(1);

        MdmChangeLog result = service.update(entity);

        assertSame(old, result);
        assertEquals("B2", result.getBatchNo());
        assertEquals("DELETE", result.getOperateType());
        // copyIfNotNull 增量拷贝：源未设置的 tableName 保持旧值
        assertEquals("mdm_change_log", result.getTableName());
        verify(mapper).updateByIdSelective(old);
    }

}
