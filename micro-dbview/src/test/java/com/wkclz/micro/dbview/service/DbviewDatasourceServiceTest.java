package com.wkclz.micro.dbview.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.UserException;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.dbview.bean.entity.DbviewDatasource;
import com.wkclz.micro.dbview.mapper.DbviewDatasourceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据源管理服务单元测试（mock Mapper + ConnectionService）
 * 覆盖：分页/选项、新增（默认值/JDBC URL 推导/重名校验）、更新（不存在/密码变更）、删除
 */
@ExtendWith(MockitoExtension.class)
class DbviewDatasourceServiceTest {

    private static final String DEFAULT_URL_SUFFIX =
        "?useUnicode=true&characterEncoding=utf-8&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai";

    @Mock
    private DbviewDatasourceMapper mapper;

    @Mock
    private DbviewConnectionService connectionService;

    private DbviewDatasourceService service;

    @BeforeEach
    void setUp() {
        service = new DbviewDatasourceService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "connectionService", connectionService);
    }

    private Page<DbviewDatasource> pageOf(DbviewDatasource ds) {
        Page<DbviewDatasource> page = new Page<>(1, 10);
        page.addAll(List.of(ds));
        page.setTotal(1);
        return page;
    }

    @Test
    void getDatasourcePageShouldReturnPageData() {
        DbviewDatasource ds = new DbviewDatasource();
        ds.setId(1L);
        when(mapper.getDatasourceList(any(DbviewDatasource.class))).thenReturn(pageOf(ds));

        PageData<DbviewDatasource> result = service.getDatasourcePage(new DbviewDatasource());
        assertEquals(1, result.getRecords().size());
        assertEquals(1L, result.getTotal());
    }

    @Test
    void getDatasourceOptionsShouldDelegateToMapper() {
        when(mapper.getDatasourceOptions()).thenReturn(List.of("ds-a", "ds-b"));
        assertEquals(List.of("ds-a", "ds-b"), service.getDatasourceOptions());
    }

    @Test
    void createShouldApplyDefaultsAndBuildJdbcUrl() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setDatasourceName("ds1");
        entity.setHost("127.0.0.1");
        entity.setDatabaseName("demo");
        entity.setPassword("plain");
        when(mapper.selectByDatasourceName("ds1")).thenReturn(null);
        when(connectionService.encryptPassword("plain")).thenReturn("enc");

        DbviewDatasource result = service.create(entity);

        assertEquals(3306, result.getPort());
        assertEquals(1, result.getStatus());
        assertEquals("jdbc:mysql://127.0.0.1:3306/demo" + DEFAULT_URL_SUFFIX, result.getJdbcUrl());
        assertEquals("enc", result.getPassword());
        verify(mapper).insert(entity);
    }

    @Test
    void createShouldKeepExplicitPortAndUrl() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setDatasourceName("ds2");
        entity.setPort(3307);
        entity.setStatus(0);
        entity.setJdbcUrl("jdbc:mysql://explicit");
        when(mapper.selectByDatasourceName("ds2")).thenReturn(null);
        when(connectionService.encryptPassword(null)).thenReturn(null);

        DbviewDatasource result = service.create(entity);
        assertEquals(3307, result.getPort());
        assertEquals(0, result.getStatus());
        assertEquals("jdbc:mysql://explicit", result.getJdbcUrl());
    }

    @Test
    void createShouldSkipDuplicateCheckWhenNameBlank() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setHost("h");
        when(connectionService.encryptPassword(null)).thenReturn(null);

        DbviewDatasource result = service.create(entity);
        assertEquals("jdbc:mysql://h:3306" + DEFAULT_URL_SUFFIX, result.getJdbcUrl());
    }

    @Test
    void createShouldRejectDuplicateName() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setDatasourceName("dup");
        DbviewDatasource existing = new DbviewDatasource();
        existing.setId(99L);
        when(mapper.selectByDatasourceName("dup")).thenReturn(existing);

        UserException ex = assertThrows(UserException.class, () -> service.create(entity));
        assertTrue(ex.getMessage() != null);
    }

    @Test
    void createShouldAllowSameIdDuplicate() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setId(7L);
        entity.setDatasourceName("same");
        DbviewDatasource existing = new DbviewDatasource();
        existing.setId(7L);
        when(mapper.selectByDatasourceName("same")).thenReturn(existing);
        when(connectionService.encryptPassword(null)).thenReturn(null);

        DbviewDatasource result = service.create(entity);
        assertNull(result.getJdbcUrl());
    }

    @Test
    void updateShouldRejectAbsentEntity() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setId(1L);
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldEncryptChangedPasswordAndDestroyPool() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setId(1L);
        entity.setPassword("new-plain");
        entity.setDatasourceName("n1");
        DbviewDatasource old = new DbviewDatasource();
        old.setId(1L);
        old.setPassword("old-enc");
        when(mapper.selectByDatasourceName("n1")).thenReturn(null);
        when(mapper.selectById(1L)).thenReturn(old);
        when(connectionService.encryptPassword("new-plain")).thenReturn("new-enc");

        DbviewDatasource result = service.update(entity);
        assertEquals("new-enc", result.getPassword());
        verify(mapper).updateByIdSelective(old);
        verify(connectionService).destroyDatasource(1L);
    }

    @Test
    void updateShouldKeepUnchangedPassword() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setId(1L);
        entity.setPassword("same-enc");
        DbviewDatasource old = new DbviewDatasource();
        old.setId(1L);
        old.setPassword("same-enc");
        when(mapper.selectById(1L)).thenReturn(old);

        DbviewDatasource result = service.update(entity);
        assertEquals("same-enc", result.getPassword());
        verify(connectionService, org.mockito.Mockito.never()).encryptPassword(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void updateShouldBuildJdbcUrlWhenBlank() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setId(1L);
        entity.setHost("10.0.0.5");
        entity.setPort(3308);
        entity.setDatabaseName("other");
        DbviewDatasource old = new DbviewDatasource();
        old.setId(1L);
        when(mapper.selectById(1L)).thenReturn(old);

        DbviewDatasource result = service.update(entity);
        assertEquals("jdbc:mysql://10.0.0.5:3308/other" + DEFAULT_URL_SUFFIX, result.getJdbcUrl());
    }

    @Test
    void removeShouldRejectAbsentEntity() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setId(2L);
        when(mapper.selectById(2L)).thenReturn(null);

        assertThrows(ValidationException.class, () -> service.remove(entity));
    }

    @Test
    void removeShouldDeleteAndDestroyPool() {
        DbviewDatasource entity = new DbviewDatasource();
        entity.setId(2L);
        DbviewDatasource old = new DbviewDatasource();
        old.setId(2L);
        when(mapper.selectById(2L)).thenReturn(old);

        DbviewDatasource result = service.remove(entity);
        assertSame(old, result);
        verify(mapper).deleteByIdEntity(old);
        verify(connectionService).destroyDatasource(2L);
    }
}
