package com.wkclz.micro.material.api;

import com.wkclz.core.identity.IdentityContext;
import com.wkclz.core.identity.UserIdentity;
import com.wkclz.micro.material.service.MdmMaterialRefService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 素材对外 API 实现单元测试：验证对引用服务的直接委托
 */
@ExtendWith(MockitoExtension.class)
class MaterialApiImplTest {

    @Mock
    private MdmMaterialRefService refService;

    @InjectMocks
    private MaterialApiImpl materialApi;

    @BeforeEach
    void setUp() {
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
    void bindShouldDelegateToRefService() {
        when(refService.bind("M1", "FORM", "F001", "描述")).thenReturn(1);

        Integer result = materialApi.bind("M1", "FORM", "F001", "描述");

        assertEquals(1, result);
        verify(refService).bind("M1", "FORM", "F001", "描述");
    }

    @Test
    void unbindShouldDelegateToRefService() {
        when(refService.unbind("M1", "FORM", "F001")).thenReturn(1);

        Integer result = materialApi.unbind("M1", "FORM", "F001");

        assertEquals(1, result);
        verify(refService).unbind("M1", "FORM", "F001");
    }

    @Test
    void checkShouldDelegateToRefService() {
        Map<String, Object> expected = new HashMap<>();
        expected.put("referenced", Boolean.TRUE);
        expected.put("count", 2L);
        when(refService.check("M1")).thenReturn(expected);

        Map<String, Object> result = materialApi.check("M1");

        assertEquals(expected, result);
        verify(refService).check("M1");
    }
}
