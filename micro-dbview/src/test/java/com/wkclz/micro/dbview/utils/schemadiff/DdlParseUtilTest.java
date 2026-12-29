package com.wkclz.micro.dbview.utils.schemadiff;

import com.wkclz.micro.dbview.utils.schemadiff.model.ColumnDef;
import com.wkclz.micro.dbview.utils.schemadiff.model.IndexDef;
import com.wkclz.micro.dbview.utils.schemadiff.model.TableStructure;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DdlParseUtilTest {

    private static final String SIMPLE_DDL = """
            CREATE TABLE `t_user` (
              `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
              `user_name` varchar(64) NOT NULL COMMENT '用户名',
              PRIMARY KEY (`id`)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';
            """;

    @Test
    void shouldParseBasicTable() {
        TableStructure ts = DdlParseUtil.parseTable(SIMPLE_DDL);
        assertEquals("t_user", ts.getTableName());
        assertEquals("用户表", ts.getTableComment());
        assertEquals("InnoDB", ts.getEngine());
        assertEquals("utf8mb4", ts.getCharset());
        assertEquals(2, ts.getColumns().size());
        assertEquals(1, ts.getIndexes().size());
    }

    @Test
    void shouldParseColumnBasics() {
        TableStructure ts = DdlParseUtil.parseTable(SIMPLE_DDL);
        ColumnDef id = ts.getColumn("id");
        assertEquals("bigint", id.getColumnType());
        assertEquals(Boolean.FALSE, id.getNullable());
        assertTrue(id.isAutoIncrement());
        assertEquals("主键", id.getColumnComment());
        assertEquals(1, id.getOrdinalPosition());

        ColumnDef name = ts.getColumn("user_name");
        assertEquals("varchar(64)", name.getColumnType());
        assertEquals(2, name.getOrdinalPosition());
    }

    @Test
    void shouldParsePrimaryKey() {
        TableStructure ts = DdlParseUtil.parseTable(SIMPLE_DDL);
        IndexDef pk = ts.getIndex("PRIMARY");
        assertTrue(pk.isPrimary());
        assertTrue(pk.isUnique());
        assertEquals("id", pk.getColumnNames().get(0));
    }

    @Test
    void shouldParseMultiTablesAndIgnoreOthers() {
        String ddl = """
                INSERT INTO t_log VALUES (1);
                -- a comment line
                CREATE TABLE `t_a` (`id` int NOT NULL);
                CREATE TABLE `t_b` (`id` int NOT NULL);
                DROP TABLE t_c;
                """;
        Map<String, TableStructure> result = DdlParseUtil.parse(ddl);
        assertEquals(2, result.size());
        assertTrue(result.containsKey("t_a"));
        assertTrue(result.containsKey("t_b"));
    }

    @Test
    void shouldThrowOnInvalidDdl() {
        assertThrows(Exception.class, () -> DdlParseUtil.parse(null));
        assertThrows(Exception.class, () -> DdlParseUtil.parse("   "));
        assertThrows(Exception.class, () -> DdlParseUtil.parseTable("INSERT INTO t VALUES (1)"));
    }

    @Test
    void shouldParseColumnAdvancedAttributes() {
        String ddl = """
                CREATE TABLE `t_order` (
                  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
                  `amount` decimal(10,2) NOT NULL DEFAULT '0.00',
                  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态',
                  `remark` varchar(255) DEFAULT NULL,
                  `json_ext` json DEFAULT NULL COMMENT '扩展{"a":1}',
                  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                  `name_cn` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL,
                  `code` varchar(32) DEFAULT 'A''B',
                  PRIMARY KEY (`id`)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
                """;
        TableStructure ts = DdlParseUtil.parseTable(ddl);
        assertEquals(9, ts.getColumns().size());

        assertEquals("bigint unsigned", ts.getColumn("id").getColumnType());
        assertEquals("decimal(10,2)", ts.getColumn("amount").getColumnType());
        assertEquals("0.00", ts.getColumn("amount").getDefaultValue());
        assertEquals("0", ts.getColumn("status").getDefaultValue());
        assertNull(ts.getColumn("remark").getDefaultValue());
        assertEquals("扩展{\"a\":1}", ts.getColumn("json_ext").getColumnComment());
        assertEquals("CURRENT_TIMESTAMP", ts.getColumn("created_at").getDefaultValue());
        assertEquals("CURRENT_TIMESTAMP", ts.getColumn("updated_at").getExtra());
        assertEquals("utf8mb4", ts.getColumn("name_cn").getColumnCharset());
        assertEquals("utf8mb4_bin", ts.getColumn("name_cn").getColumnCollate());
        assertEquals("A'B", ts.getColumn("code").getDefaultValue());
        assertEquals("utf8mb4_0900_ai_ci", ts.getCollate());
    }

    @Test
    void shouldParseAdvancedIndexesAndTableOptions() {
        String ddl = """
                CREATE TABLE `t_sku` (
                  `id` bigint NOT NULL AUTO_INCREMENT,
                  `sku_code` varchar(64) NOT NULL,
                  `spu_id` bigint NOT NULL,
                  `content` text COMMENT '全文',
                  `geo` point,
                  PRIMARY KEY (`id`,`sku_code`),
                  UNIQUE KEY `uk_spu` (`spu_id`),
                  KEY `idx_code` (`sku_code`(16)) USING BTREE,
                  FULLTEXT KEY `ft_content` (`content`),
                  SPATIAL KEY `sp_geo` (`geo`)
                ) ENGINE=InnoDB AUTO_INCREMENT=1000 DEFAULT CHARSET=utf8mb4 ROW_FORMAT=DYNAMIC COMMENT='SKU表';
                """;
        TableStructure ts = DdlParseUtil.parseTable(ddl);

        IndexDef pk = ts.getIndex("PRIMARY");
        assertEquals(2, pk.getColumnNames().size());
        assertEquals("id", pk.getColumnNames().get(0));
        assertEquals("sku_code", pk.getColumnNames().get(1));

        assertEquals(Boolean.TRUE, ts.getIndex("uk_spu").isUnique());
        assertEquals("sku_code(16)", ts.getIndex("idx_code").getColumnNames().get(0));
        assertEquals("FULLTEXT", ts.getIndex("ft_content").getIndexType());
        assertEquals("SPATIAL", ts.getIndex("sp_geo").getIndexType());
        assertEquals(5, ts.getIndexes().size());

        assertEquals(1000L, ts.getAutoIncrement());
        assertEquals("DYNAMIC", ts.getRowFormat());
    }

    @Test
    void shouldParseIndexCommentAndCaseInsensitiveName() {
        String ddl = """
                CREATE TABLE t_idx (
                  id int NOT NULL,
                  name varchar(32) DEFAULT NULL,
                  KEY `idx_name` (`name`) COMMENT '姓名''s index'
                ) ENGINE=InnoDB;
                """;
        TableStructure ts = DdlParseUtil.parseTable(ddl);
        assertEquals("姓名's index", ts.getIndex("idx_name").getComment());
        assertEquals("t_idx", ts.getTableName());
    }

    @Test
    void shouldEscapeBackslashAndSpecialCharsInStrings() {
        String ddl = """
                /* header comment */
                CREATE TABLE IF NOT EXISTS `mydb`.`t_esc` (
                  `code` varchar(32) DEFAULT 'a\\'b',
                  `txt` varchar(64) DEFAULT 'a,b(c);d'
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
                # hash comment
                CREATE TABLE `t_next` (`id` int NOT NULL);
                """;
        Map<String, TableStructure> result = DdlParseUtil.parse(ddl);
        assertEquals(2, result.size());
        TableStructure ts = result.get("t_esc");
        assertEquals("t_esc", ts.getTableName());
        assertEquals("a'b", ts.getColumn("code").getDefaultValue());
        assertEquals("a,b(c);d", ts.getColumn("txt").getDefaultValue());
        assertTrue(result.containsKey("t_next"));
    }

    @Test
    void shouldParseMysqldumpStyleTableOptions() {
        String ddl = """
                CREATE TABLE `t_dump` (
                  `id` int NOT NULL
                ) ENGINE=InnoDB DEFAULT CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci;
                """;
        TableStructure ts = DdlParseUtil.parseTable(ddl);
        assertEquals("utf8mb4", ts.getCharset());
        assertEquals("utf8mb4_general_ci", ts.getCollate());
    }

    // ===== 以下为分支覆盖补齐：解析防御分支与引号边界 =====

    @Test
    void shouldParseNullCharsetCollateAndUnknownColumnOptions() {
        String ddl = """
                CREATE TABLE `t_opt` (
                  `a` int NULL COMMENT '可空',
                  `b` varchar(10) CHARSET utf8,
                  `c` varchar(10) COLLATE utf8_bin,
                  `d` int STORAGE DISK,
                  `e` int DEFAULT (1+2)
                );
                """;
        TableStructure ts = DdlParseUtil.parseTable(ddl);
        assertEquals(Boolean.TRUE, ts.getColumn("a").getNullable());
        assertEquals("utf8", ts.getColumn("b").getColumnCharset());
        assertEquals("utf8_bin", ts.getColumn("c").getColumnCollate());
        assertEquals("1+2", ts.getColumn("e").getDefaultValue());
        assertEquals(5, ts.getColumns().size());
    }

    @Test
    void shouldThrowOnUnbalancedParenAndIncompleteColumn() {
        assertThrows(Exception.class, () -> DdlParseUtil.parseTable("CREATE TABLE t"));
        assertThrows(Exception.class, () -> DdlParseUtil.parseTable("CREATE TABLE t (`id` int"));
        assertThrows(Exception.class, () -> DdlParseUtil.parseTable("CREATE TABLE t (`id int)"));
        assertThrows(Exception.class, () -> DdlParseUtil.parseTable("CREATE TABLE t (123)"));
        assertThrows(Exception.class, () -> DdlParseUtil.parseTable("CREATE TABLE t (`b` int DEFAULT (1+2)"));
        assertThrows(Exception.class, () -> DdlParseUtil.parseTable("CREATE TABLE(`a` int)"));
        assertThrows(Exception.class, () -> DdlParseUtil.parseTable("CREATE TABLE t (`a` int, KEY `idx_x`)"));
    }

    @Test
    void shouldThrowOnUnbalancedTypeParen() {
        assertThrows(Exception.class, () -> DdlParseUtil.typeEnd("decimal(10"));
    }

    @Test
    void shouldStopColumnOptionsOnBareTrailingKeyword() {
        // 关键字后无值：取到空 token 即终止选项解析，不产生死循环
        TableStructure ts = DdlParseUtil.parseTable("CREATE TABLE t (`a` int CHARSET)");
        assertEquals(1, ts.getColumns().size());
        assertEquals("", ts.getColumn("a").getColumnCharset());
    }

    @Test
    void shouldStopColumnOptionsOnUnicodeWhitespaceTail() {
        // 列选项遇到 trim 不裁剪的空白（U+2028）时按空白兜底终止
        TableStructure ts = DdlParseUtil.parseTable("CREATE TABLE t (`a` int\u2028)");
        assertEquals(1, ts.getColumns().size());
        assertEquals("int", ts.getColumn("a").getColumnType());
    }

    @Test
    void shouldThrowOnUnclosedBacktickColumnName() {
        // 列名反引号未闭合触发列解析防御分支；整条 DDL 层面会先被括号匹配拦截，故直调列解析验证
        assertThrows(Exception.class,
            () -> org.springframework.test.util.ReflectionTestUtils.invokeMethod(
                DdlParseUtil.class, "parseColumn", "`a, b int)", 1));
    }

    @Test
    void shouldStopTableOptionsOnUnicodeWhitespaceTail() {
        // trim 不裁剪 U+2028，选项解析需按空白兜底终止
        assertEquals("InnoDB", DdlParseUtil.parseTable("CREATE TABLE t (`a` int) ENGINE=InnoDB\u2028").getEngine());
    }

    @Test
    void shouldIgnoreConstraintAndEmptyBodyPart() {
        String ddl = "CREATE TABLE t (`a` int,, CONSTRAINT `fk` FOREIGN KEY (`a`) REFERENCES o (`a`))";
        TableStructure ts = DdlParseUtil.parseTable(ddl);
        assertEquals(1, ts.getColumns().size());
        assertEquals(0, ts.getIndexes().size());
    }

    @Test
    void shouldParseStatementWithoutTrailingSemicolonAndDoubleQuotedStrings() {
        String ddl = "CREATE TABLE `t_dq` (`a` varchar(10) DEFAULT 'x''y', "
            + "`b` varchar(10) DEFAULT \"a\\\"b;c -- x # y /* z */\")";
        Map<String, TableStructure> result = DdlParseUtil.parse(ddl);
        assertEquals(1, result.size());
        assertEquals("x'y", result.get("t_dq").getColumn("a").getDefaultValue());
        assertEquals("t_dq", result.get("t_dq").getTableName());
    }

    @Test
    void shouldStopTableOptionsOnBoundaryInputs() {
        assertEquals("InnoDB", DdlParseUtil.parseTable("CREATE TABLE t (`a` int) ENGINE=InnoDB ").getEngine());
        assertNull(DdlParseUtil.parseTable("CREATE TABLE t (`a` int) InnoDB").getEngine());
        assertNull(DdlParseUtil.parseTable("CREATE TABLE t (`a` int) ENGINE=").getEngine());
        assertNull(DdlParseUtil.parseTable("CREATE TABLE t (`a` int) FOO=bar").getEngine());
    }

    @Test
    void shouldPreserveCommentMarkersInsideDoubleQuotes() {
        String text = "CREATE TABLE t (`a` varchar(10) DEFAULT \"x -- y # z /* w */\")";
        String stripped = DdlParseUtil.stripComments(text);
        assertTrue(stripped.contains("x -- y # z /* w */"));
        assertTrue(DdlParseUtil.stripComments("a -- comment\nb").contains("\n"));
        assertTrue(DdlParseUtil.stripComments("a # comment\nb").contains("\n"));
        assertFalse(DdlParseUtil.stripComments("a /* block */ b").contains("block"));
    }

    @Test
    void shouldSplitStatementsAndTopLevelRespectingQuotes() {
        assertEquals(1, DdlParseUtil.splitStatements("INSERT INTO t VALUES ('a;b', \"c;d\")").size());
        assertEquals(3, DdlParseUtil.splitStatements("a;'x';b").size());
        assertEquals(1, DdlParseUtil.splitTopLevel("`a` varchar(10) DEFAULT \"x,y\"").size());
        assertEquals(2, DdlParseUtil.splitTopLevel("a,b").size());
    }

    @Test
    void shouldFindMatchingParenAndHandleQuoteBoundary() {
        assertEquals(4, DdlParseUtil.findMatchingParen("(a,b)", 0));
        assertEquals(-1, DdlParseUtil.findMatchingParen("abc", 0));
        String doubleQuoted = "(\"a)b\")";
        assertEquals(doubleQuoted.length() - 1, DdlParseUtil.findMatchingParen(doubleQuoted, 0));
        String singleQuoted = "(')')";
        assertEquals(singleQuoted.length() - 1, DdlParseUtil.findMatchingParen(singleQuoted, 0));
    }

    @Test
    void shouldExtractValueTokenAndNormalize() {
        String[] kv = DdlParseUtil.extractValueToken("(1+2) rest");
        assertEquals("1+2", kv[0]);
        assertEquals("rest", kv[1]);
        assertThrows(Exception.class, () -> DdlParseUtil.extractValueToken("(1+2"));
        assertNull(DdlParseUtil.normalizeDefaultValue("null"));
        assertNull(DdlParseUtil.unescapeSql(null));
        assertEquals("a'b", DdlParseUtil.unescapeSql("a''b"));
        assertEquals(-1, DdlParseUtil.indexOfWhitespace("abc", 0));
        assertTrue(DdlParseUtil.abbreviate("x".repeat(80)).endsWith("..."));
        assertEquals("short", DdlParseUtil.abbreviate("short"));
    }
}
