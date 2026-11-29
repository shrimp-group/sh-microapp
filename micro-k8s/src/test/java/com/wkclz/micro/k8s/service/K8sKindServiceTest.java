package com.wkclz.micro.k8s.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.k8s.bean.kube.K8sParam;
import com.wkclz.micro.k8s.custom.K8sApi;
import com.wkclz.spring.config.SpringContextHolder;
import io.kubernetes.client.common.KubernetesListObject;
import io.kubernetes.client.openapi.ApiException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class K8sKindServiceTest {

    private final K8sKindService service = new K8sKindService();

    private MockedStatic<SpringContextHolder> springContextHolder;
    private K8sApi api;

    @AfterEach
    void tearDown() {
        if (springContextHolder != null) {
            springContextHolder.close();
            springContextHolder = null;
        }
    }

    private void stubApi() {
        api = mock(K8sApi.class);
        springContextHolder = mockStatic(SpringContextHolder.class);
        when(SpringContextHolder.getBean("k8sDeploymentImpl")).thenReturn(api);
        when(SpringContextHolder.getBean("k8sNamespaceImpl")).thenReturn(api);
    }

    private K8sParam param(String kind, String namespace) {
        K8sParam param = new K8sParam();
        param.setClusterName("c1");
        param.setKind(kind);
        param.setNamespace(namespace);
        param.setName("n1");
        return param;
    }

    @Test
    void listShouldReturnApiResult() throws Exception {
        stubApi();
        KubernetesListObject list = mock(KubernetesListObject.class);
        when(api.list(param("Deployment", "ns1"))).thenReturn(list);

        assertEquals(list, service.list(param("Deployment", "ns1")));
    }

    @Test
    void listShouldSkipNamespaceValidationForClusterScopedKind() throws Exception {
        stubApi();
        KubernetesListObject list = mock(KubernetesListObject.class);
        K8sParam param = param("Namespace", null);
        when(api.list(param)).thenReturn(list);

        assertEquals(list, service.list(param));
    }

    @Test
    void listShouldThrowWhenNamespaceMissingForNamespacedKind() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.list(param("Deployment", null)));
        assertEquals("namespace 不能为空", ex.getMessage());
    }

    @Test
    void listShouldWrapApiException() throws Exception {
        stubApi();
        when(api.list(param("Deployment", "ns1"))).thenThrow(new ApiException(500, null, "boom"));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.list(param("Deployment", "ns1")));
        assertEquals("Kind资源列表查询失败: boom", ex.getMessage());
    }

    @Test
    void yamlShouldReturnApiResult() throws Exception {
        stubApi();
        when(api.yaml(param("Deployment", "ns1"))).thenReturn("yaml-body");

        assertEquals("yaml-body", service.yaml(param("Deployment", "ns1")));
    }

    @Test
    void yamlShouldWrapApiException() throws Exception {
        stubApi();
        when(api.yaml(param("Deployment", "ns1"))).thenThrow(new ApiException(500, null, "boom"));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.yaml(param("Deployment", "ns1")));
        assertEquals("Kind资源YAML查询失败: boom", ex.getMessage());
    }

    @Test
    void createShouldReturnApiResult() throws Exception {
        stubApi();
        when(api.create(param("Deployment", "ns1"))).thenReturn("created");

        assertEquals("created", service.create(param("Deployment", "ns1")));
    }

    @Test
    void createShouldWrapApiException() throws Exception {
        stubApi();
        when(api.create(param("Deployment", "ns1"))).thenThrow(new ApiException(500, null, "boom"));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.create(param("Deployment", "ns1")));
        assertEquals("Kind资源创建失败: boom", ex.getMessage());
    }

    @Test
    void updateShouldReturnApiResult() throws Exception {
        stubApi();
        when(api.update(param("Deployment", "ns1"))).thenReturn("updated");

        assertEquals("updated", service.update(param("Deployment", "ns1")));
    }

    @Test
    void updateShouldWrapApiException() throws Exception {
        stubApi();
        when(api.update(param("Deployment", "ns1"))).thenThrow(new ApiException(500, null, "boom"));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.update(param("Deployment", "ns1")));
        assertEquals("Kind资源更新失败: boom", ex.getMessage());
    }

    @Test
    void updateShouldWrapIOException() throws Exception {
        stubApi();
        when(api.update(param("Deployment", "ns1"))).thenThrow(new IOException("bad yaml"));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.update(param("Deployment", "ns1")));
        assertEquals("Kind资源更新失败: bad yaml", ex.getMessage());
    }

    @Test
    void deleteShouldReturnApiResult() throws Exception {
        stubApi();
        when(api.delete(param("Deployment", "ns1"))).thenReturn("deleted");

        assertEquals("deleted", service.delete(param("Deployment", "ns1")));
    }

    @Test
    void deleteShouldWrapApiException() throws Exception {
        stubApi();
        when(api.delete(param("Deployment", "ns1"))).thenThrow(new ApiException(500, null, "boom"));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.delete(param("Deployment", "ns1")));
        assertEquals("Kind资源删除失败: boom", ex.getMessage());
    }
}
