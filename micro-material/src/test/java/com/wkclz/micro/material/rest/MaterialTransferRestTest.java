package com.wkclz.micro.material.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.material.bean.entity.MdmMaterialTransferLog;
import com.wkclz.micro.material.bean.req.MaterialTransferCreateReq;
import com.wkclz.micro.material.bean.req.MaterialTransferLogReq;
import com.wkclz.micro.material.bean.resp.MaterialTransferLogResp;
import com.wkclz.micro.material.service.MdmMaterialTransferLogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材转移管理 REST 单元测试（mock Service）
 * 覆盖 manage 转移 2 个端点：执行转移（参数转发）、转移记录（时间为空/非空）
 */
@ExtendWith(MockitoExtension.class)
class MaterialTransferRestTest {

    @Mock
    private MdmMaterialTransferLogService mdmMaterialTransferLogService;

    @InjectMocks
    private MaterialTransferRest materialTransferRest;

    @Test
    void createShouldDelegateIdsAndTargetUser() {
        MaterialTransferCreateReq req = new MaterialTransferCreateReq();
        req.setIds(List.of(1L, 2L));
        req.setToUserCode("U002");
        when(mdmMaterialTransferLogService.transfer(List.of(1L, 2L), "U002")).thenReturn(2);

        R<Integer> result = materialTransferRest.create(req);

        assertEquals(2, result.getData());
        verify(mdmMaterialTransferLogService).transfer(List.of(1L, 2L), "U002");
    }

    @Test
    void logShouldConvertLogsWithCreateTime() {
        MdmMaterialTransferLog log = new MdmMaterialTransferLog();
        log.setId(1L);
        log.setMaterialCode("M1");
        log.setFromUserCode("U001");
        log.setToUserCode("U002");
        log.setOperatorCode("U001");
        log.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        MaterialTransferLogReq req = new MaterialTransferLogReq();
        req.setMaterialCode("M1");
        when(mdmMaterialTransferLogService.listByMaterialCode("M1")).thenReturn(List.of(log));

        R<List<MaterialTransferLogResp>> result = materialTransferRest.log(req);

        assertEquals(1, result.getData().size());
        MaterialTransferLogResp resp = result.getData().get(0);
        assertEquals(1L, resp.getId());
        assertEquals("M1", resp.getMaterialCode());
        assertEquals("U001", resp.getFromUserCode());
        assertEquals("U002", resp.getToUserCode());
        assertEquals("U001", resp.getOperatorCode());
        assertEquals("2026-01-01T00:00", resp.getCreateTime());
    }

    @Test
    void logShouldTolerateNullCreateTime() {
        MdmMaterialTransferLog log = new MdmMaterialTransferLog();
        log.setId(2L);
        MaterialTransferLogReq req = new MaterialTransferLogReq();
        req.setMaterialCode("M1");
        when(mdmMaterialTransferLogService.listByMaterialCode("M1")).thenReturn(List.of(log));

        R<List<MaterialTransferLogResp>> result = materialTransferRest.log(req);

        assertNull(result.getData().get(0).getCreateTime());
        assertNull(result.getData().get(0).getMaterialCode());
    }
}
