package com.wkclz.micro.material.service;

import com.wkclz.core.identity.IdentityContext;
import com.wkclz.core.identity.UserIdentity;
import com.wkclz.micro.material.bean.entity.MdmMaterial;
import com.wkclz.micro.material.bean.entity.MdmMaterialTransferLog;
import com.wkclz.micro.material.mapper.MdmMaterialMapper;
import com.wkclz.micro.material.mapper.MdmMaterialTransferLogMapper;
import com.wkclz.micro.material.support.MapperInjector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材转移服务单元测试（mock Mapper）
 * 覆盖：空列表返回 0、转移更新所有者并写入转移日志、按素材查询日志
 */
@ExtendWith(MockitoExtension.class)
class MdmMaterialTransferLogServiceTest {

    @Mock
    private MdmMaterialMapper materialMapper;
    @Mock
    private MdmMaterialTransferLogMapper transferLogMapper;

    private MdmMaterialTransferLogService transferLogService;

    @BeforeEach
    void setUp() {
        transferLogService = new MdmMaterialTransferLogService();
        MapperInjector.inject(transferLogService, transferLogMapper);
        ReflectionTestUtils.setField(transferLogService, "materialMapper", materialMapper);

        UserIdentity identity = new UserIdentity();
        identity.setUserCode("U001");
        IdentityContext.set(identity, "token");
        IdentityContext.setTenantCode("T001");
    }

    @AfterEach
    void tearDown() {
        IdentityContext.clear();
    }

    private MdmMaterial material(Long id, String owner) {
        MdmMaterial material = new MdmMaterial();
        material.setId(id);
        material.setMaterialCode("M" + id);
        material.setUserCode(owner);
        material.setVersion(3);
        return material;
    }

    @Test
    void transferShouldReturnZeroWhenMaterialsAbsent() {
        when(materialMapper.selectByIds(List.of(9L))).thenReturn(List.of());

        Integer result = transferLogService.transfer(List.of(9L), "U002");

        assertEquals(0, result);
        verify(materialMapper, org.mockito.Mockito.never()).updateByIdSelective(any(MdmMaterial.class));
    }

    @Test
    void transferShouldUpdateOwnerAndWriteLog() {
        when(materialMapper.selectByIds(List.of(1L, 2L))).thenReturn(List.of(
                material(1L, "U001"),
                material(2L, "U001")));
        when(materialMapper.updateByIdSelective(any(MdmMaterial.class))).thenReturn(1);
        when(transferLogMapper.insert(any(MdmMaterialTransferLog.class))).thenReturn(1);

        Integer result = transferLogService.transfer(List.of(1L, 2L), "U002");

        assertEquals(2, result);
        ArgumentCaptor<MdmMaterial> updateCaptor = ArgumentCaptor.forClass(MdmMaterial.class);
        verify(materialMapper, org.mockito.Mockito.times(2)).updateByIdSelective(updateCaptor.capture());
        List<MdmMaterial> updates = updateCaptor.getAllValues();
        assertEquals(1L, updates.get(0).getId());
        assertEquals(3, updates.get(0).getVersion());
        assertEquals("U002", updates.get(0).getUserCode());
        assertEquals(2L, updates.get(1).getId());

        ArgumentCaptor<MdmMaterialTransferLog> logCaptor = ArgumentCaptor.forClass(MdmMaterialTransferLog.class);
        verify(transferLogMapper, org.mockito.Mockito.times(2)).insert(logCaptor.capture());
        List<MdmMaterialTransferLog> logs = logCaptor.getAllValues();
        assertEquals("M1", logs.get(0).getMaterialCode());
        assertEquals("U001", logs.get(0).getFromUserCode());
        assertEquals("U002", logs.get(0).getToUserCode());
        assertEquals("U001", logs.get(0).getOperatorCode());
        assertEquals("T001", logs.get(0).getTenantCode());
        assertEquals("U001", logs.get(0).getUserCode());
    }

    @Test
    void listByMaterialCodeShouldDelegateToMapper() {
        MdmMaterialTransferLog log = new MdmMaterialTransferLog();
        log.setMaterialCode("M1");
        when(transferLogMapper.getByMaterialCode("M1", "T001")).thenReturn(List.of(log));

        List<MdmMaterialTransferLog> result = transferLogService.listByMaterialCode("M1");

        assertEquals(1, result.size());
        assertEquals("M1", result.get(0).getMaterialCode());
    }
}
