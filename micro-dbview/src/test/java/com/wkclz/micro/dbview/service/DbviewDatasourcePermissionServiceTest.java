package com.wkclz.micro.dbview.service;

import com.github.pagehelper.Page;
import com.wkclz.core.base.PageData;
import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.UserException;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.core.identity.UserIdentity;
import com.wkclz.micro.dbview.bean.entity.DbviewDatasourcePermission;
import com.wkclz.micro.dbview.bean.enums.PermissionLevel;
import com.wkclz.micro.dbview.mapper.DbviewDatasourcePermissionMapper;
import org.junit.jupiter.api.AfterEach;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 数据源权限服务单元测试（mock Mapper + IdentityContext ThreadLocal）
 * 覆盖：CRUD、当前用户权限、权限等级查询、SQL 分级校验（未登录/无权限/类型不支持/等级不足/危险确认）
 */
@ExtendWith(MockitoExtension.class)
class DbviewDatasourcePermissionServiceTest {

    @Mock
    private DbviewDatasourcePermissionMapper mapper;

    private DbviewDatasourcePermissionService service;

    @BeforeEach
    void setUp() {
        service = new DbviewDatasourcePermissionService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
    }

    @AfterEach
    void tearDown() {
        IdentityContext.clear();
    }

    private void login(String userCode) {
        UserIdentity identity = new UserIdentity();
        identity.setUserCode(userCode);
        IdentityContext.set(identity, "token");
    }

    private Page<DbviewDatasourcePermission> pageOf(DbviewDatasourcePermission p) {
        Page<DbviewDatasourcePermission> page = new Page<>(1, 10);
        page.addAll(List.of(p));
        page.setTotal(1);
        return page;
    }

    // ===== CRUD =====

    @Test
    void getPermissionPageShouldReturnPageData() {
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setUserCode("U1");
        when(mapper.getPermissionList(any(DbviewDatasourcePermission.class))).thenReturn(pageOf(p));

        PageData<DbviewDatasourcePermission> result = service.getPermissionPage(new DbviewDatasourcePermission());
        assertEquals(1, result.getRecords().size());
    }

    @Test
    void createShouldInsertWithValidLevel() {
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setDatasourceId(1L);
        p.setUserCode("U1");
        p.setPermissionLevel("READ_ONLY");
        when(mapper.selectByDatasourceIdAndUserCode(1L, "U1")).thenReturn(null);

        assertSame(p, service.create(p));
        verify(mapper).insert(p);
    }

    @Test
    void createShouldRejectInvalidLevel() {
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setPermissionLevel("ADMIN");
        ValidationException ex = assertThrows(ValidationException.class, () -> service.create(p));
        assertTrue(ex.getMessage().contains("无效的权限等级"));
    }

    @Test
    void createShouldRejectDuplicate() {
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setDatasourceId(1L);
        p.setUserCode("U1");
        p.setPermissionLevel("READ_ONLY");
        DbviewDatasourcePermission existing = new DbviewDatasourcePermission();
        existing.setId(88L);
        when(mapper.selectByDatasourceIdAndUserCode(1L, "U1")).thenReturn(existing);

        assertThrows(UserException.class, () -> service.create(p));
    }

    @Test
    void createShouldAllowDuplicateWhenSameId() {
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setId(5L);
        p.setDatasourceId(1L);
        p.setUserCode("U1");
        p.setPermissionLevel("READ_ONLY");
        DbviewDatasourcePermission existing = new DbviewDatasourcePermission();
        existing.setId(5L);
        when(mapper.selectByDatasourceIdAndUserCode(1L, "U1")).thenReturn(existing);

        assertSame(p, service.create(p));
        verify(mapper).insert(p);
    }

    @Test
    void createShouldAllowDuplicateCheckSkipWhenParamsMissing() {
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setUserCode("U1");
        p.setPermissionLevel("DDL");
        assertSame(p, service.create(p));
        verify(mapper).insert(p);
    }

    @Test
    void updateShouldRejectAbsentEntity() {
        login("U1");
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setId(1L);
        p.setPermissionLevel("READ_ONLY");
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> service.update(p));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void updateShouldMergeSelective() {
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setId(1L);
        p.setPermissionLevel("DDL");
        DbviewDatasourcePermission old = new DbviewDatasourcePermission();
        old.setId(1L);
        old.setUserCode("U9");
        when(mapper.selectById(1L)).thenReturn(old);

        DbviewDatasourcePermission result = service.update(p);
        assertEquals("DDL", result.getPermissionLevel());
        assertEquals("U9", result.getUserCode());
        verify(mapper).updateByIdSelective(old);
    }

    @Test
    void removeShouldRejectAbsentEntity() {
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setId(2L);
        when(mapper.selectById(2L)).thenReturn(null);
        assertThrows(ValidationException.class, () -> service.remove(p));
    }

    @Test
    void removeShouldDeleteEntity() {
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setId(2L);
        DbviewDatasourcePermission old = new DbviewDatasourcePermission();
        old.setId(2L);
        when(mapper.selectById(2L)).thenReturn(old);

        assertSame(old, service.remove(p));
        verify(mapper).deleteByIdEntity(old);
    }

    // ===== 当前用户权限 =====

    @Test
    void getMyPermissionsShouldReturnEmptyWhenNotLogin() {
        assertTrue(service.getMyPermissions().isEmpty());
        verify(mapper, never()).getPermissionList(any());
    }

    @Test
    void getMyPermissionsShouldReturnList() {
        login("U1");
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setUserCode("U1");
        when(mapper.getPermissionList(any(DbviewDatasourcePermission.class))).thenReturn(List.of(p));
        assertEquals(1, service.getMyPermissions().size());
    }

    // ===== 权限等级 =====

    @Test
    void getPermissionLevelShouldReturnNullWhenAbsent() {
        when(mapper.selectByDatasourceIdAndUserCode(1L, "U1")).thenReturn(null);
        assertNull(service.getPermissionLevel(1L, "U1"));
    }

    @Test
    void getPermissionLevelShouldMapLevel() {
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setPermissionLevel("READ_WRITE");
        when(mapper.selectByDatasourceIdAndUserCode(1L, "U1")).thenReturn(p);
        assertEquals(PermissionLevel.READ_WRITE, service.getPermissionLevel(1L, "U1"));
    }

    // ===== SQL 校验 =====

    @Test
    void checkShouldRejectBlankUserCode() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.check(1L, "select 1", false));
        assertEquals("用户未登录，无法执行SQL", ex.getMessage());
    }

    @Test
    void checkShouldRejectNoPermission() {
        login("U1");
        when(mapper.selectByDatasourceIdAndUserCode(1L, "U1")).thenReturn(null);
        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.check(1L, "select 1", false));
        assertEquals("您没有该数据源的访问权限", ex.getMessage());
    }

    @Test
    void checkShouldRejectUnsupportedSqlType() {
        login("U1");
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setPermissionLevel("DDL");
        when(mapper.selectByDatasourceIdAndUserCode(1L, "U1")).thenReturn(p);
        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.check(1L, "truncate table t", true));
        assertEquals("不支持的SQL类型", ex.getMessage());
    }

    @Test
    void checkShouldRejectLevelNotEnough() {
        login("U1");
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setPermissionLevel("READ_ONLY");
        when(mapper.selectByDatasourceIdAndUserCode(1L, "U1")).thenReturn(p);
        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.check(1L, "delete from t where id=1", false));
        assertTrue(ex.getMessage().contains("READ_ONLY"));
    }

    @Test
    void checkShouldRejectDangerousWithoutConfirm() {
        login("U1");
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setPermissionLevel("DDL");
        when(mapper.selectByDatasourceIdAndUserCode(1L, "U1")).thenReturn(p);
        ValidationException ex = assertThrows(ValidationException.class,
            () -> service.check(1L, "update t set a=1", false));
        assertEquals("该SQL为危险操作，请确认后执行", ex.getMessage());
    }

    @Test
    void checkShouldPassWithConfirmAndPermission() {
        login("U1");
        DbviewDatasourcePermission p = new DbviewDatasourcePermission();
        p.setPermissionLevel("DDL");
        when(mapper.selectByDatasourceIdAndUserCode(1L, "U1")).thenReturn(p);
        service.check(1L, "update t set a=1 where id=1", true);
        service.check(1L, "drop table t", true);
        service.check(1L, "select 1", null);
    }

    // ===== 危险 SQL 判定 =====

    @Test
    void isDangerousShouldDetectUnconditionalUpdateDelete() {
        assertTrue(service.isDangerous("update t set a=1"));
        assertTrue(service.isDangerous("  delete from t"));
        assertTrue(service.isDangerous("DROP TABLE t"));
        assertTrue(service.isDangerous("truncate table t"));
    }

    @Test
    void isDangerousShouldAllowConditionalOrPlainSql() {
        org.junit.jupiter.api.Assertions.assertFalse(service.isDangerous("update t set a=1 where id=1"));
        org.junit.jupiter.api.Assertions.assertFalse(service.isDangerous("delete from t where id=1"));
        org.junit.jupiter.api.Assertions.assertFalse(service.isDangerous("select 1"));
        org.junit.jupiter.api.Assertions.assertFalse(service.isDangerous("DROP DATABASE t"));
    }
}
