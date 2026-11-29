package com.wkclz.micro.k8s.service;

import com.wkclz.core.exception.SystemException;
import com.wkclz.micro.k8s.bean.kube.K8sParam;
import com.wkclz.micro.k8s.helper.KubeConfigHelper;
import io.kubernetes.client.openapi.ApiException;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.models.V1Namespace;
import io.kubernetes.client.openapi.models.V1NamespaceList;
import io.kubernetes.client.openapi.models.V1NodeList;
import io.kubernetes.client.openapi.models.V1ObjectMeta;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class K8sClusterServiceTest {

    @Mock
    private KubeConfigHelper kubeConfigHelper;

    @InjectMocks
    private K8sClusterService service;

    private K8sParam param() {
        K8sParam param = new K8sParam();
        param.setClusterName("c1");
        return param;
    }

    @Test
    void getNodesShouldReturnNodeList() throws Exception {
        CoreV1Api api = mock(CoreV1Api.class);
        CoreV1Api.APIlistNodeRequest request = mock(CoreV1Api.APIlistNodeRequest.class);
        V1NodeList nodeList = new V1NodeList();
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        when(api.listNode()).thenReturn(request);
        when(request.execute()).thenReturn(nodeList);

        assertEquals(nodeList, service.getNodes(param()));
    }

    @Test
    void getNodesShouldThrowSystemExceptionOnApiError() throws Exception {
        CoreV1Api api = mock(CoreV1Api.class);
        CoreV1Api.APIlistNodeRequest request = mock(CoreV1Api.APIlistNodeRequest.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        when(api.listNode()).thenReturn(request);
        when(request.execute()).thenThrow(new ApiException(500, null, "boom"));

        SystemException ex = assertThrows(SystemException.class, () -> service.getNodes(param()));
        assertEquals("获取集群节点失败: boom", ex.getMessage());
    }

    @Test
    void getNamespacesShouldReturnNamespaceList() throws Exception {
        CoreV1Api api = mock(CoreV1Api.class);
        CoreV1Api.APIlistNamespaceRequest request = mock(CoreV1Api.APIlistNamespaceRequest.class);
        V1NamespaceList namespaceList = new V1NamespaceList();
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        when(api.listNamespace()).thenReturn(request);
        when(request.execute()).thenReturn(namespaceList);

        assertEquals(namespaceList, service.getNamespaces(param()));
    }

    @Test
    void getNamespacesShouldThrowSystemExceptionOnApiError() throws Exception {
        CoreV1Api api = mock(CoreV1Api.class);
        CoreV1Api.APIlistNamespaceRequest request = mock(CoreV1Api.APIlistNamespaceRequest.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        when(api.listNamespace()).thenReturn(request);
        when(request.execute()).thenThrow(new ApiException(500, null, "boom"));

        SystemException ex = assertThrows(SystemException.class, () -> service.getNamespaces(param()));
        assertEquals("获取命名空间失败: boom", ex.getMessage());
    }

    @Test
    void getNamespacesBrieflyShouldMapMetadataNames() throws Exception {
        CoreV1Api api = mock(CoreV1Api.class);
        CoreV1Api.APIlistNamespaceRequest request = mock(CoreV1Api.APIlistNamespaceRequest.class);
        V1Namespace namespace = new V1Namespace();
        V1ObjectMeta metadata = new V1ObjectMeta();
        metadata.setName("default");
        namespace.setMetadata(metadata);
        V1NamespaceList namespaceList = new V1NamespaceList();
        namespaceList.setItems(List.of(namespace));
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        when(api.listNamespace()).thenReturn(request);
        when(request.execute()).thenReturn(namespaceList);

        assertEquals(List.of("default"), service.getNamespacesBriefly(param()));
    }
}
