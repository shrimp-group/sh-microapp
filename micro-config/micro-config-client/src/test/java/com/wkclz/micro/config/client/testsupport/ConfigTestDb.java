package com.wkclz.micro.config.client.testsupport;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;

/**
 * 测试数据库基建：H2 内存库建 config_item 表与数据准备
 */
public final class ConfigTestDb {

    private ConfigTestDb() {
    }

    public static JdbcTemplate jdbc(String url) {
        return new JdbcTemplate(new SimpleDriverDataSource(new org.h2.Driver(), url, "sa", ""));
    }

    public static void ensureItemTable(JdbcTemplate jdbc) {
        jdbc.execute("create table if not exists config_item ("
            + "config_key varchar(128), config_value varchar(255), config_type varchar(16), deleted bigint)");
    }

    public static void insertItem(JdbcTemplate jdbc, String key, String value, String type, int deleted) {
        jdbc.update("insert into config_item values (?, ?, ?, ?)", key, value, type, deleted);
    }

    /**
     * 建表并全量重置数据（每测试独立数据集）
     */
    public static void insertWithTable(String url, Item... items) {
        JdbcTemplate jdbc = jdbc(url);
        ensureItemTable(jdbc);
        jdbc.update("delete from config_item");
        for (Item item : items) {
            insertItem(jdbc, item.key(), item.value(), item.type(), item.deleted());
        }
    }

    /**
     * config_item 行（key/值/类型/软删标记）
     */
    public record Item(String key, String value, String type, int deleted) {
    }

}
