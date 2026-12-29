package com.wkclz.micro.dbview.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.dbview.bean.dto.ColumnInfo;
import com.wkclz.micro.dbview.bean.dto.IndexInfo;
import com.wkclz.micro.dbview.bean.dto.TableDetail;
import com.wkclz.micro.dbview.bean.dto.TableInfo;
import com.wkclz.micro.dbview.bean.req.MetadataDetailReq;
import com.wkclz.micro.dbview.bean.req.MetadataSchemasReq;
import com.wkclz.micro.dbview.bean.req.MetadataTablesReq;
import com.wkclz.micro.dbview.service.DbviewMetadataService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 元数据 REST 单元测试：参数转发与结果透传
 */
@ExtendWith(MockitoExtension.class)
class MetadataRestTest {

    private static final String DS = "ds_x";

    @Mock
    private DbviewMetadataService metadataService;

    @InjectMocks
    private MetadataRest rest;

    private MetadataDetailReq detailReq() {
        MetadataDetailReq req = new MetadataDetailReq();
        req.setDsCode(DS);
        req.setSchemaName("demo");
        req.setTableName("t1");
        return req;
    }

    @Test
    void schemasShouldForwardDsCode() {
        when(metadataService.getSchemas(DS)).thenReturn(List.of("demo"));
        MetadataSchemasReq req = new MetadataSchemasReq();
        req.setDsCode(DS);
        assertEquals(List.of("demo"), rest.schemas(req).getData());
    }

    @Test
    void tablesShouldForwardParams() {
        TableInfo table = new TableInfo();
        table.setTableName("t1");
        when(metadataService.getTables(DS, "demo")).thenReturn(List.of(table));
        MetadataTablesReq req = new MetadataTablesReq();
        req.setDsCode(DS);
        req.setSchemaName("demo");
        assertEquals(1, rest.tables(req).getData().size());
    }

    @Test
    void tableDetailShouldForwardParams() {
        TableDetail detail = new TableDetail();
        detail.setDdl("CREATE TABLE t1");
        when(metadataService.getTableDetail(DS, "demo", "t1")).thenReturn(detail);
        assertEquals("CREATE TABLE t1", rest.tableDetail(detailReq()).getData().getDdl());
    }

    @Test
    void columnsShouldForwardParams() {
        ColumnInfo column = new ColumnInfo();
        column.setColumnName("id");
        when(metadataService.getColumns(DS, "demo", "t1")).thenReturn(List.of(column));
        assertEquals(1, rest.columns(detailReq()).getData().size());
    }

    @Test
    void indexesShouldForwardParams() {
        IndexInfo index = new IndexInfo();
        index.setIndexName("PRIMARY");
        when(metadataService.getIndexes(DS, "demo", "t1")).thenReturn(List.of(index));
        assertEquals(1, rest.indexes(detailReq()).getData().size());
    }

    @Test
    void tableDdlShouldForwardParams() {
        when(metadataService.getTableDdl(DS, "demo", "t1")).thenReturn("DDL");
        assertEquals("DDL", rest.tableDdl(detailReq()).getData());
    }

    @Test
    void refreshCacheShouldForwardDsCode() {
        assertTrue(rest.refreshCache("ds_r").getCode() == R.ok().getCode());
        verify(metadataService).refreshCache("ds_r");
    }
}
