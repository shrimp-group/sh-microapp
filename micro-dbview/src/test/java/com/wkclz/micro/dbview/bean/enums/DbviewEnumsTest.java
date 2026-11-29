package com.wkclz.micro.dbview.bean.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 枚举解析与权限等级判定测试（含 values/valueOf 合成方法覆盖）
 */
class DbviewEnumsTest {

    @Test
    void sqlTypeShouldParseAllKeywords() {
        assertEquals(SqlType.SELECT, SqlType.parse("select * from t"));
        assertEquals(SqlType.INSERT, SqlType.parse("  INSERT INTO t VALUES(1)"));
        assertEquals(SqlType.UPDATE, SqlType.parse("update t set a=1"));
        assertEquals(SqlType.DELETE, SqlType.parse("delete from t"));
        assertEquals(SqlType.ALTER, SqlType.parse("alter table t add column a int"));
        assertEquals(SqlType.CREATE, SqlType.parse("CREATE TABLE t (`id` int)"));
        assertEquals(SqlType.DROP, SqlType.parse("drop table t"));
        assertEquals(SqlType.RENAME, SqlType.parse("rename table a to b"));
        assertEquals(SqlType.SHOW, SqlType.parse("show databases"));
        assertEquals(SqlType.DESC, SqlType.parse("desc t"));
        assertEquals(SqlType.EXPLAIN, SqlType.parse("explain select 1"));
        assertEquals(SqlType.OTHER, SqlType.parse("truncate table t"));
    }

    @Test
    void sqlTypeShouldParseNullOrBlankAsOther() {
        assertEquals(SqlType.OTHER, SqlType.parse(null));
        assertEquals(SqlType.OTHER, SqlType.parse("   "));
    }

    @Test
    void sqlTypeCategories() {
        assertTrue(SqlType.SELECT.isRead());
        assertTrue(SqlType.SHOW.isRead());
        assertTrue(SqlType.DESC.isRead());
        assertTrue(SqlType.EXPLAIN.isRead());
        assertFalse(SqlType.SELECT.isWrite());
        assertFalse(SqlType.SELECT.isDdl());

        assertTrue(SqlType.INSERT.isWrite());
        assertTrue(SqlType.UPDATE.isWrite());
        assertTrue(SqlType.DELETE.isWrite());
        assertFalse(SqlType.INSERT.isRead());

        assertTrue(SqlType.ALTER.isDdl());
        assertTrue(SqlType.CREATE.isDdl());
        assertTrue(SqlType.DROP.isDdl());
        assertTrue(SqlType.RENAME.isDdl());

        assertFalse(SqlType.OTHER.isRead());
        assertFalse(SqlType.OTHER.isWrite());
        assertFalse(SqlType.OTHER.isDdl());
    }

    @Test
    void sqlTypeValuesAndValueOf() {
        assertEquals(12, SqlType.values().length);
        assertSame(SqlType.OTHER, SqlType.valueOf("OTHER"));
    }

    @Test
    void permissionLevelOfShouldMapAndRejectUnknown() {
        assertNull(PermissionLevel.of(null));
        assertSame(PermissionLevel.READ_ONLY, PermissionLevel.of("READ_ONLY"));
        assertSame(PermissionLevel.READ_WRITE, PermissionLevel.of("read_write"));
        assertSame(PermissionLevel.DDL, PermissionLevel.of("DDL"));
        assertNull(PermissionLevel.of("SUPER"));
    }

    @Test
    void permissionLevelIsAllowedMatrix() {
        assertTrue(PermissionLevel.READ_ONLY.isAllowed(SqlType.SELECT));
        assertFalse(PermissionLevel.READ_ONLY.isAllowed(SqlType.INSERT));
        assertFalse(PermissionLevel.READ_ONLY.isAllowed(SqlType.ALTER));

        assertTrue(PermissionLevel.READ_WRITE.isAllowed(SqlType.UPDATE));
        assertFalse(PermissionLevel.READ_WRITE.isAllowed(SqlType.CREATE));

        assertTrue(PermissionLevel.DDL.isAllowed(SqlType.DROP));
        assertTrue(PermissionLevel.DDL.isAllowed(SqlType.SELECT));
        assertFalse(PermissionLevel.DDL.isAllowed(SqlType.OTHER));
    }

    @Test
    void permissionLevelValuesAndValueOf() {
        assertEquals(3, PermissionLevel.values().length);
        assertSame(PermissionLevel.DDL, PermissionLevel.valueOf("DDL"));
    }

    @Test
    void ddlTypeValuesAndValueOf() {
        assertEquals(8, DdlType.values().length);
        assertSame(DdlType.ADD_COLUMN, DdlType.valueOf("ADD_COLUMN"));
    }
}
