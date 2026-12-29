package com.wkclz.micro.dbview.service;

import com.wkclz.micro.dbview.bean.dto.ColumnInfo;
import com.wkclz.micro.dbview.bean.dto.IndexInfo;
import com.wkclz.micro.dbview.bean.dto.TableDetail;
import com.wkclz.micro.dbview.bean.dto.TableInfo;
import com.wkclz.micro.dbview.config.DbviewConfig;
import com.wkclz.redis.helper.RedisHelper;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
public class DbviewMetadataService {

    private static final Logger log = LoggerFactory.getLogger(DbviewMetadataService.class);

    private static final String CACHE_PREFIX = "dbview:metadata:";

    @Resource
    private RedisHelper redisHelper;
    @Resource
    private DbviewConfig dbviewConfig;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private DbviewConnectionService connectionService;

    @SuppressWarnings("unchecked")
    public List<String> getSchemas(String dsCode) {
        log.info("查询元数据数据库列表, dsCode={}", dsCode);
        String cacheKey = CACHE_PREFIX + dsCode + ":schemas";
        Object cached = redisHelper.get(cacheKey);
        if (cached != null) {
            return (List<String>) cached;
        }
        List<String> schemas = connectionService.execute(dsCode, conn -> {
            List<String> list = new ArrayList<>();
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SHOW DATABASES")) {
                while (rs.next()) {
                    list.add(rs.getString(1));
                }
            }
            return list;
        });
        redisHelper.set(cacheKey, schemas, dbviewConfig.getMetadataCacheTtl(), TimeUnit.SECONDS);
        return schemas;
    }

    @SuppressWarnings("unchecked")
    public List<TableInfo> getTables(String dsCode, String schemaName) {
        log.info("查询元数据表列表, dsCode={}, schemaName={}", dsCode, schemaName);
        String cacheKey = CACHE_PREFIX + dsCode + ":tables:" + schemaName;
        Object cached = redisHelper.get(cacheKey);
        if (cached != null) {
            return (List<TableInfo>) cached;
        }
        List<TableInfo> tables = connectionService.execute(dsCode, conn -> {
            List<TableInfo> list = new ArrayList<>();
            String schema = schemaName != null ? schemaName : conn.getCatalog();
            String sql = "SELECT TABLE_NAME, TABLE_COMMENT, ENGINE, TABLE_ROWS, DATA_LENGTH, CREATE_TIME, UPDATE_TIME " +
                    "FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, schema);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        TableInfo info = new TableInfo();
                        info.setTableName(rs.getString("TABLE_NAME"));
                        info.setTableComment(rs.getString("TABLE_COMMENT"));
                        info.setEngine(rs.getString("ENGINE"));
                        info.setTableRows(rs.getLong("TABLE_ROWS"));
                        info.setDataLength(rs.getLong("DATA_LENGTH"));
                        info.setCreateTime(rs.getString("CREATE_TIME"));
                        info.setUpdateTime(rs.getString("UPDATE_TIME"));
                        list.add(info);
                    }
                }
            }
            return list;
        });
        redisHelper.set(cacheKey, tables, dbviewConfig.getMetadataCacheTtl(), TimeUnit.SECONDS);
        return tables;
    }

    @SuppressWarnings("unchecked")
    public List<ColumnInfo> getColumns(String dsCode, String schemaName, String tableName) {
        log.info("查询元数据字段列表, dsCode={}, schemaName={}, tableName={}", dsCode, schemaName, tableName);
        String cacheKey = CACHE_PREFIX + dsCode + ":columns:" + schemaName + ":" + tableName;
        Object cached = redisHelper.get(cacheKey);
        if (cached != null) {
            return (List<ColumnInfo>) cached;
        }
        List<ColumnInfo> columns = connectionService.execute(dsCode, conn -> {
            List<ColumnInfo> list = new ArrayList<>();
            String schema = schemaName != null ? schemaName : conn.getCatalog();
            String sql = "SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE, COLUMN_COMMENT, IS_NULLABLE, " +
                    "COLUMN_DEFAULT, COLUMN_KEY, ORDINAL_POSITION, EXTRA " +
                    "FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? " +
                    "ORDER BY ORDINAL_POSITION";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, schema);
                ps.setString(2, tableName);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ColumnInfo info = new ColumnInfo();
                        info.setTableName(rs.getString("TABLE_NAME"));
                        info.setColumnName(rs.getString("COLUMN_NAME"));
                        info.setColumnType(rs.getString("COLUMN_TYPE"));
                        info.setColumnComment(rs.getString("COLUMN_COMMENT"));
                        info.setNullable("YES".equals(rs.getString("IS_NULLABLE")));
                        info.setDefaultValue(rs.getString("COLUMN_DEFAULT"));
                        info.setIsPrimaryKey("PRI".equals(rs.getString("COLUMN_KEY")));
                        info.setOrdinalPosition(rs.getInt("ORDINAL_POSITION"));
                        info.setExtra(rs.getString("EXTRA"));
                        list.add(info);
                    }
                }
            }
            return list;
        });
        redisHelper.set(cacheKey, columns, dbviewConfig.getMetadataCacheTtl(), TimeUnit.SECONDS);
        return columns;
    }

    @SuppressWarnings("unchecked")
    public List<IndexInfo> getIndexes(String dsCode, String schemaName, String tableName) {
        log.info("查询元数据索引列表, dsCode={}, schemaName={}, tableName={}", dsCode, schemaName, tableName);
        String cacheKey = CACHE_PREFIX + dsCode + ":indexes:" + schemaName + ":" + tableName;
        Object cached = redisHelper.get(cacheKey);
        if (cached != null) {
            return (List<IndexInfo>) cached;
        }
        List<IndexInfo> indexes = connectionService.execute(dsCode, conn -> {
            List<IndexInfo> list = new ArrayList<>();
            String qualifiedTable = (schemaName != null ? "`" + schemaName + "`." : "") + "`" + tableName + "`";
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SHOW INDEX FROM " + qualifiedTable)) {
                while (rs.next()) {
                    IndexInfo info = new IndexInfo();
                    info.setIndexName(rs.getString("Key_name"));
                    info.setColumnName(rs.getString("Column_name"));
                    info.setNonUnique(rs.getInt("Non_unique") == 1);
                    info.setIndexType(rs.getString("Index_type"));
                    info.setComment(rs.getString("Index_comment"));
                    info.setSeqInIndex(rs.getInt("Seq_in_index"));
                    list.add(info);
                }
            }
            return list;
        });
        redisHelper.set(cacheKey, indexes, dbviewConfig.getMetadataCacheTtl(), TimeUnit.SECONDS);
        return indexes;
    }

    public String getTableDdl(String dsCode, String schemaName, String tableName) {
        log.info("查询建表 DDL, dsCode={}, schemaName={}, tableName={}", dsCode, schemaName, tableName);
        String cacheKey = CACHE_PREFIX + dsCode + ":ddl:" + schemaName + ":" + tableName;
        Object cached = redisHelper.get(cacheKey);
        if (cached != null) {
            return (String) cached;
        }
        String ddl = connectionService.execute(dsCode, conn -> {
            String qualifiedTable = (schemaName != null ? "`" + schemaName + "`." : "") + "`" + tableName + "`";
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SHOW CREATE TABLE " + qualifiedTable)) {
                if (rs.next()) {
                    return rs.getString(2);
                }
            }
            return null;
        });
        if (ddl != null) {
            redisHelper.set(cacheKey, ddl, dbviewConfig.getMetadataCacheTtl(), TimeUnit.SECONDS);
        }
        return ddl;
    }

    public TableDetail getTableDetail(String dsCode, String schemaName, String tableName) {
        log.info("查询表详情, dsCode={}, schemaName={}, tableName={}", dsCode, schemaName, tableName);
        List<TableInfo> tables = getTables(dsCode, schemaName);
        TableInfo matchTable = null;
        if (tables != null) {
            for (TableInfo t : tables) {
                if (tableName.equals(t.getTableName())) {
                    matchTable = t;
                    break;
                }
            }
        }
        TableDetail detail = new TableDetail();
        detail.setTableInfo(matchTable);
        detail.setColumns(getColumns(dsCode, schemaName, tableName));
        detail.setIndexes(getIndexes(dsCode, schemaName, tableName));
        detail.setDdl(getTableDdl(dsCode, schemaName, tableName));
        return detail;
    }

    public void refreshCache(String dsCode) {
        log.info("刷新元数据缓存, dsCode={}", dsCode);
        String pattern = CACHE_PREFIX + dsCode + ":*";
        Set<String> keys = redisTemplate.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisHelper.delete(keys);
        }
    }
}
