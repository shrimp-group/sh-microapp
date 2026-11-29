package com.wkclz.micro.k8s.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.k8s.bean.req.K8sKindCreateReq;
import com.wkclz.micro.k8s.bean.req.K8sKindDeleteReq;
import com.wkclz.micro.k8s.bean.req.K8sKindListReq;
import com.wkclz.micro.k8s.bean.req.K8sKindUpdateReq;
import com.wkclz.micro.k8s.bean.req.K8sKindYamlReq;
import com.wkclz.micro.k8s.service.K8sKindService;
import io.kubernetes.client.common.KubernetesListObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class K8sKindRestTest {

    @Mock
    private K8sKindService k8sKindService;

    @InjectMocks
    private K8sKindRest rest;

    @Test
    void clusterKindListShouldDelegateAndWrap() {
        K8sKindListReq req = new K8sKindListReq();
        req.setClusterName("c1");
        req.setNamespace("ns1");
        req.setKind("Pod");
        req.setName("p1");
        KubernetesListObject list = org.mockito.Mockito.mock(KubernetesListObject.class);
        when(k8sKindService.list(org.mockito.ArgumentMatchers.argThat(
                p -> "c1".equals(p.getClusterName()) && "ns1".equals(p.getNamespace())
                        && "Pod".equals(p.getKind()) && "p1".equals(p.getName())))).thenReturn(list);

        R<KubernetesListObject> result = rest.clusterKindList(req);

        assertEquals(list, result.getData());
    }

    @Test
    void clusterKindYamlShouldBuildParamManually() {
        K8sKindYamlReq req = new K8sKindYamlReq();
        req.setClusterName("c1");
        req.setNamespace("ns1");
        req.setKind("Pod");
        req.setName("p1");
        when(k8sKindService.yaml(org.mockito.ArgumentMatchers.argThat(
                p -> "c1".equals(p.getClusterName()) && "Pod".equals(p.getKind())
                        && "p1".equals(p.getName()) && "ns1".equals(p.getNamespace())))).thenReturn("yaml");

        R<String> result = rest.clusterKindYaml(req);

        assertEquals("yaml", result.getData());
    }

    @Test
    void clusterKindCreateShouldBuildParamWithYaml() {
        K8sKindCreateReq req = new K8sKindCreateReq();
        req.setClusterName("c1");
        req.setNamespace("ns1");
        req.setKind("Pod");
        req.setYaml("apiVersion: v1");
        when(k8sKindService.create(org.mockito.ArgumentMatchers.argThat(
                p -> "c1".equals(p.getClusterName()) && "Pod".equals(p.getKind())
                        && "apiVersion: v1".equals(p.getYaml())))).thenReturn("created");

        R<String> result = rest.clusterKindCreate(req);

        assertEquals("created", result.getData());
    }

    @Test
    void clusterKindUpdateShouldDelegateWithBeanCopy() {
        K8sKindUpdateReq req = new K8sKindUpdateReq();
        req.setClusterName("c1");
        req.setNamespace("ns1");
        req.setKind("Pod");
        req.setYaml("apiVersion: v1");
        when(k8sKindService.update(org.mockito.ArgumentMatchers.argThat(
                p -> "c1".equals(p.getClusterName()) && "Pod".equals(p.getKind())
                        && "apiVersion: v1".equals(p.getYaml())))).thenReturn("updated");

        R<String> result = rest.clusterKindUpdate(req);

        assertEquals("updated", result.getData());
    }

    @Test
    void clusterKindDeleteShouldBuildParamManually() {
        K8sKindDeleteReq req = new K8sKindDeleteReq();
        req.setClusterName("c1");
        req.setNamespace("ns1");
        req.setKind("Pod");
        req.setName("p1");
        when(k8sKindService.delete(org.mockito.ArgumentMatchers.argThat(
                p -> "c1".equals(p.getClusterName()) && "Pod".equals(p.getKind())
                        && "p1".equals(p.getName())))).thenReturn("deleted");

        R<String> result = rest.clusterKindDelete(req);

        assertEquals("deleted", result.getData());
    }
}
