package com.wkclz.micro.ds.testsupport;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;

/**
 * 测试数据库基建：主库 ds_source 行插入、动态 H2 库（与主库结构相同的 t_item 表）准备
 */
public final class DsTestDb {

    private DsTestDb() {
    }

    /**
     * 动态 H2 内存库直连（绕过路由）
     */
    public static JdbcTemplate dsJdbc() {
        return new JdbcTemplate(new SimpleDriverDataSource(new org.h2.Driver(), H2DsSourceLoader.H2_URL, "sa", ""));
    }

    public static void ensureItemTable(JdbcTemplate dsJdbc) {
        dsJdbc.execute("create table if not exists t_item(id bigint auto_increment primary key, name varchar(64))");
    }

    public static void insertSource(JdbcTemplate mainJdbc, String dsCode, String dsName, int readonly, int status) {
        mainJdbc.update("insert into ds_source(ds_code, ds_name, db_type, host, port, database_name, username, password,"
                + " connect_params, readonly, status, sort, version, deleted) values (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            dsCode, dsName, "MYSQL", "h", 3306, "db", "sa", "", "[]", readonly, status, 0, 0, 0);
    }

}
