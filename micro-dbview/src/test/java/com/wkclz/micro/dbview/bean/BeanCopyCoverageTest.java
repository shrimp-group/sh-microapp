package com.wkclz.micro.dbview.bean;

import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.util.List;

/**
 * bean 包实体/Dto 手写 copy/copyIfNotNull 通用反射覆盖（仅断言当前类声明字段）
 */
class BeanCopyCoverageTest {

    @Test
    void shouldCoverAllBeanCopyMethods() {
        CopyCoverageTestSupport.coverAll(List.of(
            // entity
            com.wkclz.micro.dbview.bean.entity.DbviewDatasource.class,
            com.wkclz.micro.dbview.bean.entity.DbviewDatasourcePermission.class,
            com.wkclz.micro.dbview.bean.entity.DbviewSqlHistory.class,
            // dto
            com.wkclz.micro.dbview.bean.dto.ColumnDefinition.class,
            com.wkclz.micro.dbview.bean.dto.ColumnInfo.class,
            com.wkclz.micro.dbview.bean.dto.DdlExecuteRequest.class,
            com.wkclz.micro.dbview.bean.dto.DdlPreview.class,
            com.wkclz.micro.dbview.bean.dto.DdlRequest.class,
            com.wkclz.micro.dbview.bean.dto.IndexDefinition.class,
            com.wkclz.micro.dbview.bean.dto.IndexInfo.class,
            com.wkclz.micro.dbview.bean.dto.SqlExecuteRequest.class,
            com.wkclz.micro.dbview.bean.dto.SqlResult.class,
            com.wkclz.micro.dbview.bean.dto.TableDetail.class,
            com.wkclz.micro.dbview.bean.dto.TableInfo.class,
            // req
            com.wkclz.micro.dbview.bean.req.DatasourceCreateReq.class,
            com.wkclz.micro.dbview.bean.req.DatasourceInfoReq.class,
            com.wkclz.micro.dbview.bean.req.DatasourcePageReq.class,
            com.wkclz.micro.dbview.bean.req.DatasourceRemoveReq.class,
            com.wkclz.micro.dbview.bean.req.DatasourceTestConnectionReq.class,
            com.wkclz.micro.dbview.bean.req.DatasourceUpdateReq.class,
            com.wkclz.micro.dbview.bean.req.DdlReq.class,
            com.wkclz.micro.dbview.bean.req.MetadataDetailReq.class,
            com.wkclz.micro.dbview.bean.req.MetadataSchemasReq.class,
            com.wkclz.micro.dbview.bean.req.MetadataTablesReq.class,
            com.wkclz.micro.dbview.bean.req.PermissionCreateReq.class,
            com.wkclz.micro.dbview.bean.req.PermissionPageReq.class,
            com.wkclz.micro.dbview.bean.req.PermissionRemoveReq.class,
            com.wkclz.micro.dbview.bean.req.PermissionUpdateReq.class,
            com.wkclz.micro.dbview.bean.req.SchemaDiffReq.class,
            com.wkclz.micro.dbview.bean.req.SqlExecuteReq.class,
            com.wkclz.micro.dbview.bean.req.SqlHistoryPageReq.class,
            // resp
            com.wkclz.micro.dbview.bean.resp.DatasourcePageResp.class,
            com.wkclz.micro.dbview.bean.resp.DatasourceResp.class,
            com.wkclz.micro.dbview.bean.resp.PermissionResp.class,
            com.wkclz.micro.dbview.bean.resp.SchemaDiffResp.class,
            com.wkclz.micro.dbview.bean.resp.SqlHistoryResp.class
        ));
    }
}
