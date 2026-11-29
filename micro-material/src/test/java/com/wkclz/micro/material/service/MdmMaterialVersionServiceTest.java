package com.wkclz.micro.material.service;

import com.wkclz.core.identity.IdentityContext;
import com.wkclz.core.identity.UserIdentity;
import com.wkclz.micro.material.bean.entity.MdmMaterialVersion;
import com.wkclz.micro.material.mapper.MdmMaterialVersionMapper;
import com.wkclz.micro.material.support.MapperInjector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

/**
 * 素材版本服务单元测试（mock Mapper）
 */
@ExtendWith(MockitoExtension.class)
class MdmMaterialVersionServiceTest {

    @Mock
    private MdmMaterialVersionMapper versionMapper;

    private MdmMaterialVersionService versionService;

    @BeforeEach
    void setUp() {
        versionService = new MdmMaterialVersionService();
        MapperInjector.inject(versionService, versionMapper);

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
    void listByMaterialCodeShouldDelegateToMapper() {
        MdmMaterialVersion version = new MdmMaterialVersion();
        version.setMaterialCode("M1");
        version.setVersionNo(2);
        when(versionMapper.getByMaterialCode("M1", "T001")).thenReturn(List.of(version));

        List<MdmMaterialVersion> result = versionService.listByMaterialCode("M1");

        assertEquals(1, result.size());
        assertSame(version, result.get(0));
    }
}
