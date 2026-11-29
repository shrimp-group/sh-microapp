package com.wkclz.micro.k8s.helper;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.k8s.custom.K8sApi;
import com.wkclz.spring.config.SpringContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class K8sHelperTest {

    private MockedStatic<SpringContextHolder> springContextHolder;

    @AfterEach
    void tearDown() {
        if (springContextHolder != null) {
            springContextHolder.close();
            springContextHolder = null;
        }
    }

    @Test
    void shouldInstantiateUtilityClass() {
        assertNotNull(new K8sHelper());
    }

    private void stubBean(String implName, Object bean) {
        springContextHolder = mockStatic(SpringContextHolder.class);
        when(SpringContextHolder.getBean(implName)).thenReturn(bean);
    }

    @Test
    void getImplByKindShouldReturnApiWhenBeanValid() {
        K8sApi api = mock(K8sApi.class);
        stubBean("k8sPodImpl", api);

        K8sApi result = K8sHelper.getImplByKind("Pod");

        assertNotNull(result);
        assertEquals(api, result);
    }

    @Test
    void getImplByKindShouldThrowWhenKindBlank() {
        ValidationException ex = assertThrows(ValidationException.class, () -> K8sHelper.getImplByKind(""));
        assertEquals("kind不能为空", ex.getMessage());
    }

    @Test
    void getImplByKindShouldThrowWhenKindInvalid() {
        assertThrows(ValidationException.class, () -> K8sHelper.getImplByKind("NoSuchKind"));
    }

    @Test
    void getImplByKindShouldThrowWhenBeanMissing() {
        stubBean("k8sPodImpl", null);

        assertThrows(ValidationException.class, () -> K8sHelper.getImplByKind("Pod"));
    }

    @Test
    void getImplByKindShouldThrowWhenBeanNotApi() {
        stubBean("k8sPodImpl", "not-a-k8s-api");

        assertThrows(ValidationException.class, () -> K8sHelper.getImplByKind("Pod"));
    }
}
