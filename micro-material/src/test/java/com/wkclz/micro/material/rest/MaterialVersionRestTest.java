package com.wkclz.micro.material.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.material.bean.entity.MdmMaterialVersion;
import com.wkclz.micro.material.bean.req.MaterialVersionListReq;
import com.wkclz.micro.material.bean.req.MaterialVersionRollbackReq;
import com.wkclz.micro.material.bean.resp.MaterialVersionResp;
import com.wkclz.micro.material.service.MdmMaterialVersionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

/**
 * 素材版本管理 REST 单元测试（mock Service）
 * 覆盖 manage 版本 2 个端点：列表（含时间为空）、回滚固定提示
 */
@ExtendWith(MockitoExtension.class)
class MaterialVersionRestTest {

    @Mock
    private MdmMaterialVersionService mdmMaterialVersionService;

    @InjectMocks
    private MaterialVersionRest materialVersionRest;

    @Test
    void listShouldConvertVersionsToResp() {
        MdmMaterialVersion version = new MdmMaterialVersion();
        version.setId(1L);
        version.setMaterialCode("M1");
        version.setVersionNo(2);
        version.setFileId("F1");
        version.setFileName("a.png");
        version.setFileSize(10L);
        version.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        version.setCreateBy("admin");
        MaterialVersionListReq req = new MaterialVersionListReq();
        req.setMaterialCode("M1");
        when(mdmMaterialVersionService.listByMaterialCode("M1")).thenReturn(List.of(version));

        R<List<MaterialVersionResp>> result = materialVersionRest.list(req);

        assertEquals(1, result.getData().size());
        MaterialVersionResp resp = result.getData().get(0);
        assertEquals(1L, resp.getId());
        assertEquals(2, resp.getVersionNo());
        assertEquals("F1", resp.getFileId());
        assertEquals("2026-01-01T00:00", resp.getCreateTime());
        assertEquals("admin", resp.getCreateBy());
    }

    @Test
    void listShouldTolerateNullCreateTime() {
        MdmMaterialVersion version = new MdmMaterialVersion();
        version.setId(2L);
        version.setMaterialCode("M1");
        MaterialVersionListReq req = new MaterialVersionListReq();
        req.setMaterialCode("M1");
        when(mdmMaterialVersionService.listByMaterialCode("M1")).thenReturn(List.of(version));

        R<List<MaterialVersionResp>> result = materialVersionRest.list(req);

        assertNull(result.getData().get(0).getCreateTime());
        assertNull(result.getData().get(0).getCreateBy());
    }

    @Test
    void rollbackShouldReturnFixedNotice() {
        MaterialVersionRollbackReq req = new MaterialVersionRollbackReq();
        req.setMaterialCode("M1");

        R<String> result = materialVersionRest.rollback(req);

        assertEquals("版本回滚需通过替换文件实现", result.getData());
    }
}
