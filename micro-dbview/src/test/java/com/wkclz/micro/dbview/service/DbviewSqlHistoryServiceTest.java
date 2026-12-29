package com.wkclz.micro.dbview.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.micro.dbview.bean.entity.DbviewSqlHistory;
import com.wkclz.micro.dbview.mapper.DbviewSqlHistoryMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * SQL 执行历史服务单元测试：分页查询与历史落库字段装配
 */
@ExtendWith(MockitoExtension.class)
class DbviewSqlHistoryServiceTest {

    @Mock
    private DbviewSqlHistoryMapper mapper;

    private DbviewSqlHistoryService service;

    @BeforeEach
    void setUp() {
        service = new DbviewSqlHistoryService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @Test
    void getHistoryPageShouldReturnPageData() {
        DbviewSqlHistory history = new DbviewSqlHistory();
        history.setSqlText("select 1");
        Page<DbviewSqlHistory> page = new Page<>(1, 10);
        page.addAll(List.of(history));
        page.setTotal(1);
        when(mapper.getHistoryList(any(DbviewSqlHistory.class))).thenReturn(page);

        PageData<DbviewSqlHistory> result = service.getHistoryPage(new DbviewSqlHistory());
        assertEquals(1, result.getRecords().size());
        assertEquals(1L, result.getTotal());
    }

    @Test
    void insertHistoryShouldAssembleEntity() {
        service.insertHistory("ds_x", "U1", "select 1", "SELECT", 1, 10L, 20L, null);

        ArgumentCaptor<DbviewSqlHistory> captor = ArgumentCaptor.forClass(DbviewSqlHistory.class);
        verify(mapper).insert(captor.capture());
        DbviewSqlHistory saved = captor.getValue();
        assertEquals("ds_x", saved.getDsCode());
        assertEquals("U1", saved.getUserCode());
        assertEquals("select 1", saved.getSqlText());
        assertEquals("SELECT", saved.getSqlType());
        assertEquals(1, saved.getStatus());
        assertEquals(10L, saved.getAffectedRows());
        assertEquals(20L, saved.getCostMs());
        assertNull(saved.getErrorMessage());
    }
}
