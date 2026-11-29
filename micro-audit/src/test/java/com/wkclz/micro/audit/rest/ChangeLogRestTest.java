package com.wkclz.micro.audit.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.audit.bean.entity.MdmChangeLog;
import com.wkclz.micro.audit.bean.req.ChangeLogInfoReq;
import com.wkclz.micro.audit.bean.req.ChangeLogPageReq;
import com.wkclz.micro.audit.bean.resp.ChangeLogInfoResp;
import com.wkclz.micro.audit.bean.resp.ChangeLogPageResp;
import com.wkclz.micro.audit.service.MdmChangeLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 变更记录 REST 单元测试（mock Service）：验证参数转发与 JSON 字符串→Map 组装
 */
@ExtendWith(MockitoExtension.class)
class ChangeLogRestTest {

    @Mock
    private MdmChangeLogService mdmChangeLogService;

    @InjectMocks
    private ChangeLogRest changeLogRest;

    @Test
    void pageShouldMapJsonAndSkipBlankJson() {
        ChangeLogPageReq req = new ChangeLogPageReq();
        req.setCurrent(1L);
        req.setSize(10L);
        req.setTableName("mdm_change_log");

        MdmChangeLog withJson = new MdmChangeLog();
        withJson.setId(1L);
        withJson.setBatchNo("B1");
        withJson.setTableName("t1");
        withJson.setOperateType("UPDATE");
        withJson.setDataFrom("{\"name\":\"from\"}");
        withJson.setDataTo("{\"name\":\"to\"}");

        MdmChangeLog blankJson = new MdmChangeLog();
        blankJson.setId(2L);

        PageData<MdmChangeLog> page = PageData.of(List.of(withJson, blankJson), 2L, 1L, 10L);
        when(mdmChangeLogService.getChangeLogPage(any(MdmChangeLog.class))).thenReturn(page);

        R<PageData<ChangeLogPageResp>> result = changeLogRest.mdmChangeLogPage(req);

        assertEquals(2, result.getData().getRecords().size());
        ChangeLogPageResp first = result.getData().getRecords().get(0);
        assertEquals("B1", first.getBatchNo());
        assertEquals("from", first.getDataFromEntity().get("name"));
        assertEquals("to", first.getDataToEntity().get("name"));

        ChangeLogPageResp second = result.getData().getRecords().get(1);
        assertNull(second.getDataFromEntity());
        assertNull(second.getDataToEntity());

        ArgumentCaptor<MdmChangeLog> captor = ArgumentCaptor.forClass(MdmChangeLog.class);
        verify(mdmChangeLogService).getChangeLogPage(captor.capture());
        assertEquals("mdm_change_log", captor.getValue().getTableName());
    }

    @Test
    void infoShouldMapJsonFields() {
        ChangeLogInfoReq req = new ChangeLogInfoReq();
        req.setId(1L);

        MdmChangeLog entity = new MdmChangeLog();
        entity.setId(1L);
        entity.setBatchNo("B1");
        entity.setOperateType("INSERT");
        entity.setDataFrom("{\"tableName\":\"t1\"}");
        entity.setDataTo("{\"tableName\":\"t2\"}");
        when(mdmChangeLogService.selectById(1L)).thenReturn(entity);

        R<ChangeLogInfoResp> result = changeLogRest.mdmChangeLogInfo(req);

        assertNotNull(result.getData());
        assertEquals("B1", result.getData().getBatchNo());
        assertEquals("INSERT", result.getData().getOperateType());
        assertEquals("t1", result.getData().getDataFromEntity().get("tableName"));
        assertEquals("t2", result.getData().getDataToEntity().get("tableName"));
        verify(mdmChangeLogService).selectById(1L);
    }

    @Test
    void infoShouldSkipBlankJsonFields() {
        ChangeLogInfoReq req = new ChangeLogInfoReq();
        req.setId(2L);

        MdmChangeLog entity = new MdmChangeLog();
        entity.setId(2L);
        entity.setDataFrom(" ");
        entity.setDataTo(" ");
        when(mdmChangeLogService.selectById(2L)).thenReturn(entity);

        R<ChangeLogInfoResp> result = changeLogRest.mdmChangeLogInfo(req);

        assertNull(result.getData().getDataFromEntity());
        assertNull(result.getData().getDataToEntity());
    }

}
