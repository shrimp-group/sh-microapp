package com.wkclz.micro.material.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.material.bean.entity.MdmMaterialRef;
import com.wkclz.micro.material.bean.req.MaterialRefBindReq;
import com.wkclz.micro.material.bean.req.MaterialRefListReq;
import com.wkclz.micro.material.bean.req.MaterialRefUnbindReq;
import com.wkclz.micro.material.bean.resp.MaterialRefCheckResp;
import com.wkclz.micro.material.bean.resp.MaterialRefResp;
import com.wkclz.micro.material.service.MdmMaterialRefService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材引用管理 REST 单元测试（mock Service）
 * 覆盖 manage 引用 4 个端点：注册/解绑/列表/检测
 */
@ExtendWith(MockitoExtension.class)
class MaterialRefRestTest {

    @Mock
    private MdmMaterialRefService mdmMaterialRefService;

    @InjectMocks
    private MaterialRefRest materialRefRest;

    @Test
    void bindShouldDelegateWithReqFields() {
        MaterialRefBindReq req = new MaterialRefBindReq();
        req.setMaterialCode("M1");
        req.setBizType("FORM");
        req.setBizCode("F001");
        req.setRefDesc("表单封面");
        when(mdmMaterialRefService.bind("M1", "FORM", "F001", "表单封面")).thenReturn(1);

        R<Integer> result = materialRefRest.bind(req);

        assertEquals(1, result.getData());
        verify(mdmMaterialRefService).bind("M1", "FORM", "F001", "表单封面");
    }

    @Test
    void unbindShouldDelegateWithReqFields() {
        MaterialRefUnbindReq req = new MaterialRefUnbindReq();
        req.setMaterialCode("M1");
        req.setBizType("FORM");
        req.setBizCode("F001");
        when(mdmMaterialRefService.unbind("M1", "FORM", "F001")).thenReturn(1);

        R<Integer> result = materialRefRest.unbind(req);

        assertEquals(1, result.getData());
        verify(mdmMaterialRefService).unbind("M1", "FORM", "F001");
    }

    @Test
    void listShouldConvertRefsToResp() {
        MdmMaterialRef ref = new MdmMaterialRef();
        ref.setId(1L);
        ref.setMaterialCode("M1");
        ref.setBizType("FORM");
        ref.setBizCode("F001");
        ref.setRefDesc("表单封面");
        MaterialRefListReq req = new MaterialRefListReq();
        req.setMaterialCode("M1");
        when(mdmMaterialRefService.listByMaterialCode("M1")).thenReturn(List.of(ref));

        R<List<MaterialRefResp>> result = materialRefRest.list(req);

        assertEquals(1, result.getData().size());
        assertEquals("M1", result.getData().get(0).getMaterialCode());
        assertEquals("F001", result.getData().get(0).getBizCode());
    }

    @Test
    void checkShouldConvertResultMap() {
        Map<String, Object> checkResult = new HashMap<>();
        checkResult.put("referenced", Boolean.TRUE);
        checkResult.put("count", 3L);
        when(mdmMaterialRefService.check("M1")).thenReturn(checkResult);

        R<MaterialRefCheckResp> result = materialRefRest.check("M1");

        assertTrue(result.getData().getReferenced());
        assertEquals(3L, result.getData().getCount());
    }

    @Test
    void checkShouldHandleNotReferenced() {
        Map<String, Object> checkResult = new HashMap<>();
        checkResult.put("referenced", Boolean.FALSE);
        checkResult.put("count", 0L);
        when(mdmMaterialRefService.check("M2")).thenReturn(checkResult);

        R<MaterialRefCheckResp> result = materialRefRest.check("M2");

        assertFalse(result.getData().getReferenced());
        assertEquals(0L, result.getData().getCount());
    }
}
