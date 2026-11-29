package com.wkclz.micro.k8s.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.k8s.bean.req.K8sClusterReq;
import com.wkclz.micro.k8s.service.K8sClusterService;
import io.kubernetes.client.openapi.models.V1NamespaceList;
import io.kubernetes.client.openapi.models.V1NodeList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class K8sRestTest {

    @Mock
    private K8sClusterService k8sClusterService;

    @InjectMocks
    private K8sRest rest;

    private K8sClusterReq req() {
        K8sClusterReq req = new K8sClusterReq();
        req.setClusterName("c1");
        return req;
    }

    @Test
    void clusterNodesShouldDelegateAndWrap() {
        V1NodeList nodeList = new V1NodeList();
        when(k8sClusterService.getNodes(org.mockito.ArgumentMatchers.argThat(
                p -> "c1".equals(p.getClusterName())))).thenReturn(nodeList);

        R<V1NodeList> result = rest.clusterNodes(req());

        assertNotNull(result.getData());
        assertEquals(nodeList, result.getData());
        verify(k8sClusterService).getNodes(org.mockito.ArgumentMatchers.argThat(
                p -> "c1".equals(p.getClusterName())));
    }

    @Test
    void clusterNamespacesShouldDelegateAndWrap() {
        V1NamespaceList namespaceList = new V1NamespaceList();
        when(k8sClusterService.getNamespaces(org.mockito.ArgumentMatchers.argThat(
                p -> "c1".equals(p.getClusterName())))).thenReturn(namespaceList);

        R<V1NamespaceList> result = rest.clusterNamespaces(req());

        assertEquals(namespaceList, result.getData());
    }

    @Test
    void clusterNamespacesBrieflyShouldDelegateAndWrap() {
        when(k8sClusterService.getNamespacesBriefly(org.mockito.ArgumentMatchers.argThat(
                p -> "c1".equals(p.getClusterName())))).thenReturn(List.of("default"));

        R<List<String>> result = rest.clusterNamespacesBriefly(req());

        assertEquals(List.of("default"), result.getData());
    }
}
