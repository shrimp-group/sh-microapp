package com.wkclz.micro.material.service;

import com.wkclz.core.identity.IdentityContext;
import com.wkclz.core.identity.UserIdentity;
import com.wkclz.micro.material.bean.entity.MdmMaterialRef;
import com.wkclz.micro.material.mapper.MdmMaterialRefMapper;
import com.wkclz.micro.material.support.MapperInjector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材引用服务单元测试（mock Mapper）
 * 覆盖：绑定字段填充、按业务解绑、按素材查询、引用检测（含 count 为空/为 0）
 */
@ExtendWith(MockitoExtension.class)
class MdmMaterialRefServiceTest {

    @Mock
    private MdmMaterialRefMapper refMapper;

    private MdmMaterialRefService refService;

    @BeforeEach
    void setUp() {
        refService = new MdmMaterialRefService();
        MapperInjector.inject(refService, refMapper);

        UserIdentity identity = new UserIdentity();
        identity.setUserCode("U001");
        IdentityContext.set(identity, "token");
        IdentityContext.setTenantCode("T001");
    }

    @AfterEach
    void tearDown() {
        IdentityContext.clear();
    }

    @Test
    void bindShouldFillIdentityAndInsert() {
        when(refMapper.insert(org.mockito.ArgumentMatchers.any(MdmMaterialRef.class))).thenReturn(1);

        Integer result = refService.bind("M1", "FORM", "F001", "表单封面");

        assertEquals(1, result);
        ArgumentCaptor<MdmMaterialRef> captor = ArgumentCaptor.forClass(MdmMaterialRef.class);
        verify(refMapper).insert(captor.capture());
        MdmMaterialRef inserted = captor.getValue();
        assertEquals("M1", inserted.getMaterialCode());
        assertEquals("FORM", inserted.getBizType());
        assertEquals("F001", inserted.getBizCode());
        assertEquals("表单封面", inserted.getRefDesc());
        assertEquals("T001", inserted.getTenantCode());
        assertEquals("U001", inserted.getUserCode());
    }

    @Test
    void unbindShouldDeleteByBizWithTenant() {
        when(refMapper.deleteByBiz("M1", "FORM", "F001", "T001")).thenReturn(1);

        Integer result = refService.unbind("M1", "FORM", "F001");

        assertEquals(1, result);
        verify(refMapper).deleteByBiz("M1", "FORM", "F001", "T001");
    }

    @Test
    void listByMaterialCodeShouldDelegateToMapper() {
        MdmMaterialRef ref = new MdmMaterialRef();
        ref.setMaterialCode("M1");
        when(refMapper.getByMaterialCode("M1", "T001")).thenReturn(List.of(ref));

        List<MdmMaterialRef> result = refService.listByMaterialCode("M1");

        assertEquals(1, result.size());
        assertSame(ref, result.get(0));
    }

    @Test
    void checkShouldReturnReferencedWhenCountPositive() {
        when(refMapper.countByMaterialCode("M1", "T001")).thenReturn(5L);

        Map<String, Object> result = refService.check("M1");

        assertTrue((Boolean) result.get("referenced"));
        assertEquals(5L, result.get("count"));
    }

    @Test
    void checkShouldReturnNotReferencedWhenCountZero() {
        when(refMapper.countByMaterialCode("M1", "T001")).thenReturn(0L);

        Map<String, Object> result = refService.check("M1");

        assertFalse((Boolean) result.get("referenced"));
        assertEquals(0L, result.get("count"));
    }

    @Test
    void checkShouldNormalizeNullCountToZero() {
        when(refMapper.countByMaterialCode("M1", "T001")).thenReturn(null);

        Map<String, Object> result = refService.check("M1");

        assertFalse((Boolean) result.get("referenced"));
        assertEquals(0L, result.get("count"));
    }
}
