package com.wkclz.micro.dbview.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.dbview.bean.dto.SqlExecuteRequest;
import com.wkclz.micro.dbview.bean.dto.SqlResult;
import com.wkclz.micro.dbview.bean.entity.DbviewSqlHistory;
import com.wkclz.micro.dbview.bean.req.SqlHistoryPageReq;
import com.wkclz.micro.dbview.bean.resp.SqlHistoryResp;
import com.wkclz.micro.dbview.service.DbviewSqlService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * SQL 执行 REST 单元测试：执行透传与历史分页转换
 */
@ExtendWith(MockitoExtension.class)
class SqlRestTest {

    @Mock
    private DbviewSqlService sqlService;

    @InjectMocks
    private SqlRest rest;

    @Test
    void executeShouldReturnSqlResult() {
        SqlResult result = new SqlResult();
        result.setSqlType("SELECT");
        result.setTotal(3L);
        SqlExecuteRequest request = new SqlExecuteRequest();
        request.setDatasourceId(1L);
        request.setSql("select 1");
        when(sqlService.execute(request)).thenReturn(result);

        R<SqlResult> resp = rest.execute(request);
        assertEquals("SELECT", resp.getData().getSqlType());
        assertEquals(3L, resp.getData().getTotal());
    }

    @Test
    void historyPageShouldConvertToResp() {
        DbviewSqlHistory history = new DbviewSqlHistory();
        history.setDatasourceId(1L);
        history.setSqlText("select 1");
        history.setSqlType("SELECT");
        when(sqlService.getHistoryPage(any(DbviewSqlHistory.class))).thenReturn(PageData.of(List.of(history), 1L));

        R<PageData<SqlHistoryResp>> resp = rest.historyPage(new SqlHistoryPageReq());
        assertEquals(1, resp.getData().getRecords().size());
        assertEquals(1L, resp.getData().getRecords().get(0).getDatasourceId());
        assertEquals("SELECT", resp.getData().getRecords().get(0).getSqlType());
    }
}
