package com.wkclz.micro.k8s.custom;

import com.wkclz.micro.k8s.bean.kube.K8sParam;
import com.wkclz.micro.k8s.bean.kube.Kind;
import com.wkclz.micro.k8s.custom.impl.K8sClusterRoleBindingImpl;
import com.wkclz.micro.k8s.custom.impl.K8sClusterRoleImpl;
import com.wkclz.micro.k8s.custom.impl.K8sConfigMapImpl;
import com.wkclz.micro.k8s.custom.impl.K8sCronJobImpl;
import com.wkclz.micro.k8s.custom.impl.K8sCustomResourceDefinitionImpl;
import com.wkclz.micro.k8s.custom.impl.K8sDaemonSetImpl;
import com.wkclz.micro.k8s.custom.impl.K8sDeploymentImpl;
import com.wkclz.micro.k8s.custom.impl.K8sEndpointSliceImpl;
import com.wkclz.micro.k8s.custom.impl.K8sEndpointsImpl;
import com.wkclz.micro.k8s.custom.impl.K8sEventImpl;
import com.wkclz.micro.k8s.custom.impl.K8sIngressImpl;
import com.wkclz.micro.k8s.custom.impl.K8sJobImpl;
import com.wkclz.micro.k8s.custom.impl.K8sNamespaceImpl;
import com.wkclz.micro.k8s.custom.impl.K8sNetworkPolicyImpl;
import com.wkclz.micro.k8s.custom.impl.K8sPersistentVolumeClaimImpl;
import com.wkclz.micro.k8s.custom.impl.K8sPodDisruptionBudgetImpl;
import com.wkclz.micro.k8s.custom.impl.K8sPodImpl;
import com.wkclz.micro.k8s.custom.impl.K8sReplicaSetImpl;
import com.wkclz.micro.k8s.custom.impl.K8sResourceQuotaImpl;
import com.wkclz.micro.k8s.custom.impl.K8sRoleBindingImpl;
import com.wkclz.micro.k8s.custom.impl.K8sRoleImpl;
import com.wkclz.micro.k8s.custom.impl.K8sSecretImpl;
import com.wkclz.micro.k8s.custom.impl.K8sServiceAccountImpl;
import com.wkclz.micro.k8s.custom.impl.K8sServiceImpl;
import com.wkclz.micro.k8s.custom.impl.K8sStatefulSetImpl;
import com.wkclz.micro.k8s.helper.KubeConfigHelper;
import io.kubernetes.client.common.KubernetesListObject;
import io.kubernetes.client.openapi.apis.ApiextensionsV1Api;
import io.kubernetes.client.openapi.apis.AppsV1Api;
import io.kubernetes.client.openapi.apis.BatchV1Api;
import io.kubernetes.client.openapi.apis.CoreV1Api;
import io.kubernetes.client.openapi.apis.DiscoveryV1Api;
import io.kubernetes.client.openapi.apis.NetworkingV1Api;
import io.kubernetes.client.openapi.apis.PolicyV1Api;
import io.kubernetes.client.openapi.apis.RbacAuthorizationV1Api;
import io.kubernetes.client.openapi.models.CoreV1Event;
import io.kubernetes.client.openapi.models.CoreV1EventList;
import io.kubernetes.client.openapi.models.V1ConfigMap;
import io.kubernetes.client.openapi.models.V1ConfigMapList;
import io.kubernetes.client.openapi.models.V1CronJob;
import io.kubernetes.client.openapi.models.V1CronJobList;
import io.kubernetes.client.openapi.models.V1CustomResourceDefinition;
import io.kubernetes.client.openapi.models.V1CustomResourceDefinitionList;
import io.kubernetes.client.openapi.models.V1DaemonSet;
import io.kubernetes.client.openapi.models.V1DaemonSetList;
import io.kubernetes.client.openapi.models.V1Deployment;
import io.kubernetes.client.openapi.models.V1DeploymentList;
import io.kubernetes.client.openapi.models.V1EndpointSlice;
import io.kubernetes.client.openapi.models.V1EndpointSliceList;
import io.kubernetes.client.openapi.models.V1Endpoints;
import io.kubernetes.client.openapi.models.V1EndpointsList;
import io.kubernetes.client.openapi.models.V1Ingress;
import io.kubernetes.client.openapi.models.V1IngressList;
import io.kubernetes.client.openapi.models.V1Job;
import io.kubernetes.client.openapi.models.V1JobList;
import io.kubernetes.client.openapi.models.V1Namespace;
import io.kubernetes.client.openapi.models.V1NamespaceList;
import io.kubernetes.client.openapi.models.V1NetworkPolicy;
import io.kubernetes.client.openapi.models.V1NetworkPolicyList;
import io.kubernetes.client.openapi.models.V1ObjectMeta;
import io.kubernetes.client.openapi.models.V1PersistentVolumeClaim;
import io.kubernetes.client.openapi.models.V1PersistentVolumeClaimList;
import io.kubernetes.client.openapi.models.V1Pod;
import io.kubernetes.client.openapi.models.V1PodDisruptionBudget;
import io.kubernetes.client.openapi.models.V1PodDisruptionBudgetList;
import io.kubernetes.client.openapi.models.V1PodList;
import io.kubernetes.client.openapi.models.V1ReplicaSet;
import io.kubernetes.client.openapi.models.V1ReplicaSetList;
import io.kubernetes.client.openapi.models.V1ResourceQuota;
import io.kubernetes.client.openapi.models.V1ResourceQuotaList;
import io.kubernetes.client.openapi.models.V1Role;
import io.kubernetes.client.openapi.models.V1RoleBinding;
import io.kubernetes.client.openapi.models.V1RoleBindingList;
import io.kubernetes.client.openapi.models.V1RoleList;
import io.kubernetes.client.openapi.models.V1Secret;
import io.kubernetes.client.openapi.models.V1SecretList;
import io.kubernetes.client.openapi.models.V1Service;
import io.kubernetes.client.openapi.models.V1ServiceAccount;
import io.kubernetes.client.openapi.models.V1ServiceAccountList;
import io.kubernetes.client.openapi.models.V1ServiceList;
import io.kubernetes.client.openapi.models.V1StatefulSet;
import io.kubernetes.client.openapi.models.V1StatefulSetList;
import io.kubernetes.client.openapi.models.V1Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 22 个真实 K8sApi 实现（K8s SDK 全 mock）：逐实现覆盖 list 全/命名空间分支、
 * yaml/create/update/delete 五个操作；Pod 附加 label 过滤全分支。
 */
@ExtendWith(MockitoExtension.class)
class K8sCustomImplTest {

    private static final String V1 = "v1";
    private static final String APPS = "apps/v1";
    private static final String BATCH = "batch/v1";
    private static final String RBAC = "rbac.authorization.k8s.io/v1";
    private static final String NETWORKING = "networking.k8s.io/v1";
    private static final String POLICY = "policy/v1";
    private static final String DISCOVERY = "discovery.k8s.io/v1";
    private static final String APIEXTENSIONS = "apiextensions.k8s.io/v1";

    @Mock
    private KubeConfigHelper kubeConfigHelper;

    private K8sParam param(String kind) {
        return param(Kind.valueOf(kind));
    }

    private K8sParam paramIn(String kind, String namespace) {
        K8sParam param = param(kind);
        param.setNamespace(namespace);
        return param;
    }

    private K8sParam paramNamed(String kind, String name) {
        K8sParam param = param(kind);
        param.setName(name);
        return param;
    }

    private K8sParam param(Kind kind) {
        K8sParam param = new K8sParam();
        param.setClusterName("c1");
        param.setKind(kind.name());
        param.setNamespace("ns1");
        param.setName("p1");
        param.setYaml(yamlOf(kind));
        return param;
    }

    private static String yamlOf(Kind kind) {
        return yamlOf(apiVersionOf(kind), kind.name());
    }

    private static String apiVersionOf(Kind kind) {
        return switch (kind) {
            case Deployment, DaemonSet, ReplicaSet, StatefulSet -> APPS;
            case Job, CronJob -> BATCH;
            case Role, RoleBinding, ClusterRole, ClusterRoleBinding -> RBAC;
            case Ingress, NetworkPolicy -> NETWORKING;
            case PodDisruptionBudget -> POLICY;
            case EndpointSlice -> DISCOVERY;
            case CustomResourceDefinition -> APIEXTENSIONS;
            default -> V1;
        };
    }

    private static String yamlOf(String apiVersion, String kind) {
        return "apiVersion: " + apiVersion + "\nkind: " + kind
                + "\nmetadata:\n  name: p1\n  namespace: ns1\n";
    }

    private <T> T newImpl(Class<T> type) throws Exception {
        T impl = type.getDeclaredConstructor().newInstance();
        ReflectionTestUtils.setField(impl, "kubeConfigHelper", kubeConfigHelper);
        return impl;
    }

    // ---------- CoreV1Api 组 ----------

    @Test
    void podImplShouldCoverListFilterAndCrud() throws Exception {
        K8sPodImpl impl = newImpl(K8sPodImpl.class);
        CoreV1Api api = mock(CoreV1Api.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.Pod);

        CoreV1Api.APIlistPodForAllNamespacesRequest listAll = mock(CoreV1Api.APIlistPodForAllNamespacesRequest.class);
        V1PodList allList = new V1PodList();
        when(api.listPodForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.Pod.name(), null)));

        CoreV1Api.APIlistNamespacedPodRequest listNs = mock(CoreV1Api.APIlistNamespacedPodRequest.class);
        V1Pod matched = new V1Pod().metadata(new V1ObjectMeta().labels(Map.of("app", "myapp")));
        V1Pod noMetadata = new V1Pod();
        V1Pod noLabels = new V1Pod().metadata(new V1ObjectMeta());
        V1Pod mismatched = new V1Pod().metadata(new V1ObjectMeta().labels(Map.of("other", "x")));
        when(api.listNamespacedPod("ns1")).thenReturn(listNs);

        // 带 name 过滤：list 内部会重建 items，故使用独立实例
        V1PodList filterList = new V1PodList().items(List.of(matched, noMetadata, noLabels, mismatched));
        when(listNs.execute()).thenReturn(filterList);
        K8sParam filterParam = paramNamed(Kind.Pod.name(), "myapp");
        KubernetesListObject filtered = impl.list(filterParam);
        assertEquals(1, ((V1PodList) filtered).getItems().size());
        assertSame(matched, ((V1PodList) filtered).getItems().get(0));

        // 无 name：不做 label 过滤
        V1PodList unfilteredList = new V1PodList().items(List.of(matched, noMetadata, noLabels, mismatched));
        when(listNs.execute()).thenReturn(unfilteredList);
        KubernetesListObject unfiltered = impl.list(paramNamed(Kind.Pod.name(), null));
        assertEquals(4, ((V1PodList) unfiltered).getItems().size());

        V1Pod pod = new V1Pod().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));
        CoreV1Api.APIreadNamespacedPodRequest readReq = mock(CoreV1Api.APIreadNamespacedPodRequest.class);
        when(api.readNamespacedPod("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(pod);
        assertTrue(impl.yaml(param(Kind.Pod)).contains("p1"));

        CoreV1Api.APIcreateNamespacedPodRequest createReq = mock(CoreV1Api.APIcreateNamespacedPodRequest.class);
        when(api.createNamespacedPod(eq("ns1"), any(V1Pod.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(pod);
        assertNotNull(impl.create(param(Kind.Pod)));

        CoreV1Api.APIreplaceNamespacedPodRequest replaceReq = mock(CoreV1Api.APIreplaceNamespacedPodRequest.class);
        when(api.replaceNamespacedPod(eq("p1"), eq("ns1"), any(V1Pod.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(pod);
        assertNotNull(impl.update(param(Kind.Pod)));

        CoreV1Api.APIdeleteNamespacedPodRequest deleteReq = mock(CoreV1Api.APIdeleteNamespacedPodRequest.class);
        when(api.deleteNamespacedPod("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(pod);
        assertNotNull(impl.delete(param(Kind.Pod)));
    }

    @Test
    void configMapImplShouldCoverAllOps() throws Exception {
        K8sConfigMapImpl impl = newImpl(K8sConfigMapImpl.class);
        CoreV1Api api = mock(CoreV1Api.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.ConfigMap);
        V1ConfigMap configMap = new V1ConfigMap().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        CoreV1Api.APIlistConfigMapForAllNamespacesRequest listAll = mock(CoreV1Api.APIlistConfigMapForAllNamespacesRequest.class);
        V1ConfigMapList allList = new V1ConfigMapList();
        when(api.listConfigMapForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.ConfigMap.name(), null)));

        CoreV1Api.APIlistNamespacedConfigMapRequest listNs = mock(CoreV1Api.APIlistNamespacedConfigMapRequest.class);
        V1ConfigMapList nsList = new V1ConfigMapList();
        when(api.listNamespacedConfigMap("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        CoreV1Api.APIreadNamespacedConfigMapRequest readReq = mock(CoreV1Api.APIreadNamespacedConfigMapRequest.class);
        when(api.readNamespacedConfigMap("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(configMap);
        assertTrue(impl.yaml(param).contains("p1"));

        CoreV1Api.APIcreateNamespacedConfigMapRequest createReq = mock(CoreV1Api.APIcreateNamespacedConfigMapRequest.class);
        when(api.createNamespacedConfigMap(eq("ns1"), any(V1ConfigMap.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(configMap);
        assertNotNull(impl.create(param));

        CoreV1Api.APIreplaceNamespacedConfigMapRequest replaceReq = mock(CoreV1Api.APIreplaceNamespacedConfigMapRequest.class);
        when(api.replaceNamespacedConfigMap(eq("p1"), eq("ns1"), any(V1ConfigMap.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(configMap);
        assertNotNull(impl.update(param));

        CoreV1Api.APIdeleteNamespacedConfigMapRequest deleteReq = mock(CoreV1Api.APIdeleteNamespacedConfigMapRequest.class);
        when(api.deleteNamespacedConfigMap("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void eventImplShouldCoverAllOps() throws Exception {
        K8sEventImpl impl = newImpl(K8sEventImpl.class);
        CoreV1Api api = mock(CoreV1Api.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.Event);
        CoreV1Event event = new CoreV1Event().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        CoreV1Api.APIlistEventForAllNamespacesRequest listAll = mock(CoreV1Api.APIlistEventForAllNamespacesRequest.class);
        CoreV1EventList allList = new CoreV1EventList();
        when(api.listEventForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.Event.name(), null)));

        CoreV1Api.APIlistNamespacedEventRequest listNs = mock(CoreV1Api.APIlistNamespacedEventRequest.class);
        CoreV1EventList nsList = new CoreV1EventList();
        when(api.listNamespacedEvent("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        CoreV1Api.APIreadNamespacedEventRequest readReq = mock(CoreV1Api.APIreadNamespacedEventRequest.class);
        when(api.readNamespacedEvent("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(event);
        assertTrue(impl.yaml(param).contains("p1"));

        CoreV1Api.APIcreateNamespacedEventRequest createReq = mock(CoreV1Api.APIcreateNamespacedEventRequest.class);
        when(api.createNamespacedEvent(eq("ns1"), any(CoreV1Event.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(event);
        assertNotNull(impl.create(param));

        CoreV1Api.APIreplaceNamespacedEventRequest replaceReq = mock(CoreV1Api.APIreplaceNamespacedEventRequest.class);
        when(api.replaceNamespacedEvent(eq("p1"), eq("ns1"), any(CoreV1Event.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(event);
        assertNotNull(impl.update(param));

        CoreV1Api.APIdeleteNamespacedEventRequest deleteReq = mock(CoreV1Api.APIdeleteNamespacedEventRequest.class);
        when(api.deleteNamespacedEvent("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void persistentVolumeClaimImplShouldCoverAllOps() throws Exception {
        K8sPersistentVolumeClaimImpl impl = newImpl(K8sPersistentVolumeClaimImpl.class);
        CoreV1Api api = mock(CoreV1Api.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.PersistentVolumeClaim);
        V1PersistentVolumeClaim pvc = new V1PersistentVolumeClaim().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        CoreV1Api.APIlistPersistentVolumeClaimForAllNamespacesRequest listAll =
                mock(CoreV1Api.APIlistPersistentVolumeClaimForAllNamespacesRequest.class);
        V1PersistentVolumeClaimList allList = new V1PersistentVolumeClaimList();
        when(api.listPersistentVolumeClaimForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.PersistentVolumeClaim.name(), null)));

        CoreV1Api.APIlistNamespacedPersistentVolumeClaimRequest listNs =
                mock(CoreV1Api.APIlistNamespacedPersistentVolumeClaimRequest.class);
        V1PersistentVolumeClaimList nsList = new V1PersistentVolumeClaimList();
        when(api.listNamespacedPersistentVolumeClaim("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        CoreV1Api.APIreadNamespacedPersistentVolumeClaimRequest readReq =
                mock(CoreV1Api.APIreadNamespacedPersistentVolumeClaimRequest.class);
        when(api.readNamespacedPersistentVolumeClaim("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(pvc);
        assertTrue(impl.yaml(param).contains("p1"));

        CoreV1Api.APIcreateNamespacedPersistentVolumeClaimRequest createReq =
                mock(CoreV1Api.APIcreateNamespacedPersistentVolumeClaimRequest.class);
        when(api.createNamespacedPersistentVolumeClaim(eq("ns1"), any(V1PersistentVolumeClaim.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(pvc);
        assertNotNull(impl.create(param));

        CoreV1Api.APIreplaceNamespacedPersistentVolumeClaimRequest replaceReq =
                mock(CoreV1Api.APIreplaceNamespacedPersistentVolumeClaimRequest.class);
        when(api.replaceNamespacedPersistentVolumeClaim(eq("p1"), eq("ns1"), any(V1PersistentVolumeClaim.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(pvc);
        assertNotNull(impl.update(param));

        CoreV1Api.APIdeleteNamespacedPersistentVolumeClaimRequest deleteReq =
                mock(CoreV1Api.APIdeleteNamespacedPersistentVolumeClaimRequest.class);
        when(api.deleteNamespacedPersistentVolumeClaim("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(pvc);
        assertNotNull(impl.delete(param));
    }

    @Test
    void secretImplShouldCoverAllOps() throws Exception {
        K8sSecretImpl impl = newImpl(K8sSecretImpl.class);
        CoreV1Api api = mock(CoreV1Api.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.Secret);
        V1Secret secret = new V1Secret().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        CoreV1Api.APIlistSecretForAllNamespacesRequest listAll = mock(CoreV1Api.APIlistSecretForAllNamespacesRequest.class);
        V1SecretList allList = new V1SecretList();
        when(api.listSecretForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.Secret.name(), null)));

        CoreV1Api.APIlistNamespacedSecretRequest listNs = mock(CoreV1Api.APIlistNamespacedSecretRequest.class);
        V1SecretList nsList = new V1SecretList();
        when(api.listNamespacedSecret("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        CoreV1Api.APIreadNamespacedSecretRequest readReq = mock(CoreV1Api.APIreadNamespacedSecretRequest.class);
        when(api.readNamespacedSecret("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(secret);
        assertTrue(impl.yaml(param).contains("p1"));

        CoreV1Api.APIcreateNamespacedSecretRequest createReq = mock(CoreV1Api.APIcreateNamespacedSecretRequest.class);
        when(api.createNamespacedSecret(eq("ns1"), any(V1Secret.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(secret);
        assertNotNull(impl.create(param));

        CoreV1Api.APIreplaceNamespacedSecretRequest replaceReq = mock(CoreV1Api.APIreplaceNamespacedSecretRequest.class);
        when(api.replaceNamespacedSecret(eq("p1"), eq("ns1"), any(V1Secret.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(secret);
        assertNotNull(impl.update(param));

        CoreV1Api.APIdeleteNamespacedSecretRequest deleteReq = mock(CoreV1Api.APIdeleteNamespacedSecretRequest.class);
        when(api.deleteNamespacedSecret("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void serviceAccountImplShouldCoverAllOps() throws Exception {
        K8sServiceAccountImpl impl = newImpl(K8sServiceAccountImpl.class);
        CoreV1Api api = mock(CoreV1Api.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.ServiceAccount);
        V1ServiceAccount serviceAccount = new V1ServiceAccount().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        CoreV1Api.APIlistServiceAccountForAllNamespacesRequest listAll = mock(CoreV1Api.APIlistServiceAccountForAllNamespacesRequest.class);
        V1ServiceAccountList allList = new V1ServiceAccountList();
        when(api.listServiceAccountForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.ServiceAccount.name(), null)));

        CoreV1Api.APIlistNamespacedServiceAccountRequest listNs = mock(CoreV1Api.APIlistNamespacedServiceAccountRequest.class);
        V1ServiceAccountList nsList = new V1ServiceAccountList();
        when(api.listNamespacedServiceAccount("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        CoreV1Api.APIreadNamespacedServiceAccountRequest readReq = mock(CoreV1Api.APIreadNamespacedServiceAccountRequest.class);
        when(api.readNamespacedServiceAccount("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(serviceAccount);
        assertTrue(impl.yaml(param).contains("p1"));

        CoreV1Api.APIcreateNamespacedServiceAccountRequest createReq = mock(CoreV1Api.APIcreateNamespacedServiceAccountRequest.class);
        when(api.createNamespacedServiceAccount(eq("ns1"), any(V1ServiceAccount.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(serviceAccount);
        assertNotNull(impl.create(param));

        CoreV1Api.APIreplaceNamespacedServiceAccountRequest replaceReq = mock(CoreV1Api.APIreplaceNamespacedServiceAccountRequest.class);
        when(api.replaceNamespacedServiceAccount(eq("p1"), eq("ns1"), any(V1ServiceAccount.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(serviceAccount);
        assertNotNull(impl.update(param));

        CoreV1Api.APIdeleteNamespacedServiceAccountRequest deleteReq = mock(CoreV1Api.APIdeleteNamespacedServiceAccountRequest.class);
        when(api.deleteNamespacedServiceAccount("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(serviceAccount);
        assertNotNull(impl.delete(param));
    }

    @Test
    void serviceImplShouldCoverAllOps() throws Exception {
        K8sServiceImpl impl = newImpl(K8sServiceImpl.class);
        CoreV1Api api = mock(CoreV1Api.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.Service);
        V1Service service = new V1Service().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        CoreV1Api.APIlistServiceForAllNamespacesRequest listAll = mock(CoreV1Api.APIlistServiceForAllNamespacesRequest.class);
        V1ServiceList allList = new V1ServiceList();
        when(api.listServiceForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.Service.name(), null)));

        CoreV1Api.APIlistNamespacedServiceRequest listNs = mock(CoreV1Api.APIlistNamespacedServiceRequest.class);
        V1ServiceList nsList = new V1ServiceList();
        when(api.listNamespacedService("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        CoreV1Api.APIreadNamespacedServiceRequest readReq = mock(CoreV1Api.APIreadNamespacedServiceRequest.class);
        when(api.readNamespacedService("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(service);
        assertTrue(impl.yaml(param).contains("p1"));

        CoreV1Api.APIcreateNamespacedServiceRequest createReq = mock(CoreV1Api.APIcreateNamespacedServiceRequest.class);
        when(api.createNamespacedService(eq("ns1"), any(V1Service.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(service);
        assertNotNull(impl.create(param));

        CoreV1Api.APIreplaceNamespacedServiceRequest replaceReq = mock(CoreV1Api.APIreplaceNamespacedServiceRequest.class);
        when(api.replaceNamespacedService(eq("p1"), eq("ns1"), any(V1Service.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(service);
        assertNotNull(impl.update(param));

        CoreV1Api.APIdeleteNamespacedServiceRequest deleteReq = mock(CoreV1Api.APIdeleteNamespacedServiceRequest.class);
        when(api.deleteNamespacedService("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(service);
        assertNotNull(impl.delete(param));
    }

    @Test
    void endpointsImplShouldCoverAllOps() throws Exception {
        K8sEndpointsImpl impl = newImpl(K8sEndpointsImpl.class);
        CoreV1Api api = mock(CoreV1Api.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.Endpoints);
        V1Endpoints endpoints = new V1Endpoints().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        CoreV1Api.APIlistEndpointsForAllNamespacesRequest listAll = mock(CoreV1Api.APIlistEndpointsForAllNamespacesRequest.class);
        V1EndpointsList allList = new V1EndpointsList();
        when(api.listEndpointsForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.Endpoints.name(), null)));

        CoreV1Api.APIlistNamespacedEndpointsRequest listNs = mock(CoreV1Api.APIlistNamespacedEndpointsRequest.class);
        V1EndpointsList nsList = new V1EndpointsList();
        when(api.listNamespacedEndpoints("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        CoreV1Api.APIreadNamespacedEndpointsRequest readReq = mock(CoreV1Api.APIreadNamespacedEndpointsRequest.class);
        when(api.readNamespacedEndpoints("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(endpoints);
        assertTrue(impl.yaml(param).contains("p1"));

        CoreV1Api.APIcreateNamespacedEndpointsRequest createReq = mock(CoreV1Api.APIcreateNamespacedEndpointsRequest.class);
        when(api.createNamespacedEndpoints(eq("ns1"), any(V1Endpoints.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(endpoints);
        assertNotNull(impl.create(param));

        CoreV1Api.APIreplaceNamespacedEndpointsRequest replaceReq = mock(CoreV1Api.APIreplaceNamespacedEndpointsRequest.class);
        when(api.replaceNamespacedEndpoints(eq("p1"), eq("ns1"), any(V1Endpoints.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(endpoints);
        assertNotNull(impl.update(param));

        CoreV1Api.APIdeleteNamespacedEndpointsRequest deleteReq = mock(CoreV1Api.APIdeleteNamespacedEndpointsRequest.class);
        when(api.deleteNamespacedEndpoints("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void resourceQuotaImplShouldCoverAllOps() throws Exception {
        K8sResourceQuotaImpl impl = newImpl(K8sResourceQuotaImpl.class);
        CoreV1Api api = mock(CoreV1Api.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.ResourceQuota);
        V1ResourceQuota quota = new V1ResourceQuota().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        CoreV1Api.APIlistResourceQuotaForAllNamespacesRequest listAll = mock(CoreV1Api.APIlistResourceQuotaForAllNamespacesRequest.class);
        V1ResourceQuotaList allList = new V1ResourceQuotaList();
        when(api.listResourceQuotaForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.ResourceQuota.name(), null)));

        CoreV1Api.APIlistNamespacedResourceQuotaRequest listNs = mock(CoreV1Api.APIlistNamespacedResourceQuotaRequest.class);
        V1ResourceQuotaList nsList = new V1ResourceQuotaList();
        when(api.listNamespacedResourceQuota("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        CoreV1Api.APIreadNamespacedResourceQuotaRequest readReq = mock(CoreV1Api.APIreadNamespacedResourceQuotaRequest.class);
        when(api.readNamespacedResourceQuota("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(quota);
        assertTrue(impl.yaml(param).contains("p1"));

        CoreV1Api.APIcreateNamespacedResourceQuotaRequest createReq = mock(CoreV1Api.APIcreateNamespacedResourceQuotaRequest.class);
        when(api.createNamespacedResourceQuota(eq("ns1"), any(V1ResourceQuota.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(quota);
        assertNotNull(impl.create(param));

        CoreV1Api.APIreplaceNamespacedResourceQuotaRequest replaceReq = mock(CoreV1Api.APIreplaceNamespacedResourceQuotaRequest.class);
        when(api.replaceNamespacedResourceQuota(eq("p1"), eq("ns1"), any(V1ResourceQuota.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(quota);
        assertNotNull(impl.update(param));

        CoreV1Api.APIdeleteNamespacedResourceQuotaRequest deleteReq = mock(CoreV1Api.APIdeleteNamespacedResourceQuotaRequest.class);
        when(api.deleteNamespacedResourceQuota("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(quota);
        assertNotNull(impl.delete(param));
    }

    @Test
    void namespaceImplShouldCoverAllOps() throws Exception {
        K8sNamespaceImpl impl = newImpl(K8sNamespaceImpl.class);
        CoreV1Api api = mock(CoreV1Api.class);
        when(kubeConfigHelper.getCoreV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.Namespace);
        V1Namespace namespace = new V1Namespace().metadata(new V1ObjectMeta().name("p1"));

        CoreV1Api.APIlistNamespaceRequest listReq = mock(CoreV1Api.APIlistNamespaceRequest.class);
        V1NamespaceList list = new V1NamespaceList();
        when(api.listNamespace()).thenReturn(listReq);
        when(listReq.execute()).thenReturn(list);
        assertSame(list, impl.list(param));

        CoreV1Api.APIreadNamespaceRequest readReq = mock(CoreV1Api.APIreadNamespaceRequest.class);
        when(api.readNamespace("p1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(namespace);
        assertTrue(impl.yaml(param).contains("p1"));

        CoreV1Api.APIcreateNamespaceRequest createReq = mock(CoreV1Api.APIcreateNamespaceRequest.class);
        when(api.createNamespace(any(V1Namespace.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(namespace);
        assertNotNull(impl.create(param));

        CoreV1Api.APIreplaceNamespaceRequest replaceReq = mock(CoreV1Api.APIreplaceNamespaceRequest.class);
        when(api.replaceNamespace(eq("p1"), any(V1Namespace.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(namespace);
        assertNotNull(impl.update(param));

        CoreV1Api.APIdeleteNamespaceRequest deleteReq = mock(CoreV1Api.APIdeleteNamespaceRequest.class);
        when(api.deleteNamespace("p1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    // ---------- AppsV1Api 组 ----------

    @Test
    void deploymentImplShouldCoverAllOps() throws Exception {
        K8sDeploymentImpl impl = newImpl(K8sDeploymentImpl.class);
        AppsV1Api api = mock(AppsV1Api.class);
        when(kubeConfigHelper.getAppsV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.Deployment);
        V1Deployment deployment = new V1Deployment().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        AppsV1Api.APIlistDeploymentForAllNamespacesRequest listAll = mock(AppsV1Api.APIlistDeploymentForAllNamespacesRequest.class);
        V1DeploymentList allList = new V1DeploymentList();
        when(api.listDeploymentForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.Deployment.name(), null)));

        AppsV1Api.APIlistNamespacedDeploymentRequest listNs = mock(AppsV1Api.APIlistNamespacedDeploymentRequest.class);
        V1DeploymentList nsList = new V1DeploymentList();
        when(api.listNamespacedDeployment("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        AppsV1Api.APIreadNamespacedDeploymentRequest readReq = mock(AppsV1Api.APIreadNamespacedDeploymentRequest.class);
        when(api.readNamespacedDeployment("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(deployment);
        assertTrue(impl.yaml(param).contains("p1"));

        AppsV1Api.APIcreateNamespacedDeploymentRequest createReq = mock(AppsV1Api.APIcreateNamespacedDeploymentRequest.class);
        when(api.createNamespacedDeployment(eq("ns1"), any(V1Deployment.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(deployment);
        assertNotNull(impl.create(param));

        AppsV1Api.APIreplaceNamespacedDeploymentRequest replaceReq = mock(AppsV1Api.APIreplaceNamespacedDeploymentRequest.class);
        when(api.replaceNamespacedDeployment(eq("p1"), eq("ns1"), any(V1Deployment.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(deployment);
        assertNotNull(impl.update(param));

        AppsV1Api.APIdeleteNamespacedDeploymentRequest deleteReq = mock(AppsV1Api.APIdeleteNamespacedDeploymentRequest.class);
        when(api.deleteNamespacedDeployment("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void daemonSetImplShouldCoverAllOps() throws Exception {
        K8sDaemonSetImpl impl = newImpl(K8sDaemonSetImpl.class);
        AppsV1Api api = mock(AppsV1Api.class);
        when(kubeConfigHelper.getAppsV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.DaemonSet);
        V1DaemonSet daemonSet = new V1DaemonSet().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        AppsV1Api.APIlistDaemonSetForAllNamespacesRequest listAll = mock(AppsV1Api.APIlistDaemonSetForAllNamespacesRequest.class);
        V1DaemonSetList allList = new V1DaemonSetList();
        when(api.listDaemonSetForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.DaemonSet.name(), null)));

        AppsV1Api.APIlistNamespacedDaemonSetRequest listNs = mock(AppsV1Api.APIlistNamespacedDaemonSetRequest.class);
        V1DaemonSetList nsList = new V1DaemonSetList();
        when(api.listNamespacedDaemonSet("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        AppsV1Api.APIreadNamespacedDaemonSetRequest readReq = mock(AppsV1Api.APIreadNamespacedDaemonSetRequest.class);
        when(api.readNamespacedDaemonSet("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(daemonSet);
        assertTrue(impl.yaml(param).contains("p1"));

        AppsV1Api.APIcreateNamespacedDaemonSetRequest createReq = mock(AppsV1Api.APIcreateNamespacedDaemonSetRequest.class);
        when(api.createNamespacedDaemonSet(eq("ns1"), any(V1DaemonSet.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(daemonSet);
        assertNotNull(impl.create(param));

        AppsV1Api.APIreplaceNamespacedDaemonSetRequest replaceReq = mock(AppsV1Api.APIreplaceNamespacedDaemonSetRequest.class);
        when(api.replaceNamespacedDaemonSet(eq("p1"), eq("ns1"), any(V1DaemonSet.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(daemonSet);
        assertNotNull(impl.update(param));

        AppsV1Api.APIdeleteNamespacedDaemonSetRequest deleteReq = mock(AppsV1Api.APIdeleteNamespacedDaemonSetRequest.class);
        when(api.deleteNamespacedDaemonSet("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void replicaSetImplShouldCoverAllOps() throws Exception {
        K8sReplicaSetImpl impl = newImpl(K8sReplicaSetImpl.class);
        AppsV1Api api = mock(AppsV1Api.class);
        when(kubeConfigHelper.getAppsV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.ReplicaSet);
        V1ReplicaSet replicaSet = new V1ReplicaSet().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        AppsV1Api.APIlistReplicaSetForAllNamespacesRequest listAll = mock(AppsV1Api.APIlistReplicaSetForAllNamespacesRequest.class);
        V1ReplicaSetList allList = new V1ReplicaSetList();
        when(api.listReplicaSetForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.ReplicaSet.name(), null)));

        AppsV1Api.APIlistNamespacedReplicaSetRequest listNs = mock(AppsV1Api.APIlistNamespacedReplicaSetRequest.class);
        V1ReplicaSetList nsList = new V1ReplicaSetList();
        when(api.listNamespacedReplicaSet("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        AppsV1Api.APIreadNamespacedReplicaSetRequest readReq = mock(AppsV1Api.APIreadNamespacedReplicaSetRequest.class);
        when(api.readNamespacedReplicaSet("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(replicaSet);
        assertTrue(impl.yaml(param).contains("p1"));

        AppsV1Api.APIcreateNamespacedReplicaSetRequest createReq = mock(AppsV1Api.APIcreateNamespacedReplicaSetRequest.class);
        when(api.createNamespacedReplicaSet(eq("ns1"), any(V1ReplicaSet.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(replicaSet);
        assertNotNull(impl.create(param));

        AppsV1Api.APIreplaceNamespacedReplicaSetRequest replaceReq = mock(AppsV1Api.APIreplaceNamespacedReplicaSetRequest.class);
        when(api.replaceNamespacedReplicaSet(eq("p1"), eq("ns1"), any(V1ReplicaSet.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(replicaSet);
        assertNotNull(impl.update(param));

        AppsV1Api.APIdeleteNamespacedReplicaSetRequest deleteReq = mock(AppsV1Api.APIdeleteNamespacedReplicaSetRequest.class);
        when(api.deleteNamespacedReplicaSet("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void statefulSetImplShouldCoverAllOps() throws Exception {
        K8sStatefulSetImpl impl = newImpl(K8sStatefulSetImpl.class);
        AppsV1Api api = mock(AppsV1Api.class);
        when(kubeConfigHelper.getAppsV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.StatefulSet);
        V1StatefulSet statefulSet = new V1StatefulSet().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        AppsV1Api.APIlistStatefulSetForAllNamespacesRequest listAll = mock(AppsV1Api.APIlistStatefulSetForAllNamespacesRequest.class);
        V1StatefulSetList allList = new V1StatefulSetList();
        when(api.listStatefulSetForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.StatefulSet.name(), null)));

        AppsV1Api.APIlistNamespacedStatefulSetRequest listNs = mock(AppsV1Api.APIlistNamespacedStatefulSetRequest.class);
        V1StatefulSetList nsList = new V1StatefulSetList();
        when(api.listNamespacedStatefulSet("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        AppsV1Api.APIreadNamespacedStatefulSetRequest readReq = mock(AppsV1Api.APIreadNamespacedStatefulSetRequest.class);
        when(api.readNamespacedStatefulSet("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(statefulSet);
        assertTrue(impl.yaml(param).contains("p1"));

        AppsV1Api.APIcreateNamespacedStatefulSetRequest createReq = mock(AppsV1Api.APIcreateNamespacedStatefulSetRequest.class);
        when(api.createNamespacedStatefulSet(eq("ns1"), any(V1StatefulSet.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(statefulSet);
        assertNotNull(impl.create(param));

        AppsV1Api.APIreplaceNamespacedStatefulSetRequest replaceReq = mock(AppsV1Api.APIreplaceNamespacedStatefulSetRequest.class);
        when(api.replaceNamespacedStatefulSet(eq("p1"), eq("ns1"), any(V1StatefulSet.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(statefulSet);
        assertNotNull(impl.update(param));

        AppsV1Api.APIdeleteNamespacedStatefulSetRequest deleteReq = mock(AppsV1Api.APIdeleteNamespacedStatefulSetRequest.class);
        when(api.deleteNamespacedStatefulSet("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    // ---------- BatchV1Api 组 ----------

    @Test
    void cronJobImplShouldCoverAllOps() throws Exception {
        K8sCronJobImpl impl = newImpl(K8sCronJobImpl.class);
        BatchV1Api api = mock(BatchV1Api.class);
        when(kubeConfigHelper.getBatchV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.CronJob);
        V1CronJob cronJob = new V1CronJob().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        BatchV1Api.APIlistCronJobForAllNamespacesRequest listAll = mock(BatchV1Api.APIlistCronJobForAllNamespacesRequest.class);
        V1CronJobList allList = new V1CronJobList();
        when(api.listCronJobForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.CronJob.name(), null)));

        BatchV1Api.APIlistNamespacedCronJobRequest listNs = mock(BatchV1Api.APIlistNamespacedCronJobRequest.class);
        V1CronJobList nsList = new V1CronJobList();
        when(api.listNamespacedCronJob("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        BatchV1Api.APIreadNamespacedCronJobRequest readReq = mock(BatchV1Api.APIreadNamespacedCronJobRequest.class);
        when(api.readNamespacedCronJob("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(cronJob);
        assertTrue(impl.yaml(param).contains("p1"));

        BatchV1Api.APIcreateNamespacedCronJobRequest createReq = mock(BatchV1Api.APIcreateNamespacedCronJobRequest.class);
        when(api.createNamespacedCronJob(eq("ns1"), any(V1CronJob.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(cronJob);
        assertNotNull(impl.create(param));

        BatchV1Api.APIreplaceNamespacedCronJobRequest replaceReq = mock(BatchV1Api.APIreplaceNamespacedCronJobRequest.class);
        when(api.replaceNamespacedCronJob(eq("p1"), eq("ns1"), any(V1CronJob.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(cronJob);
        assertNotNull(impl.update(param));

        BatchV1Api.APIdeleteNamespacedCronJobRequest deleteReq = mock(BatchV1Api.APIdeleteNamespacedCronJobRequest.class);
        when(api.deleteNamespacedCronJob("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void jobImplShouldCoverAllOps() throws Exception {
        K8sJobImpl impl = newImpl(K8sJobImpl.class);
        BatchV1Api api = mock(BatchV1Api.class);
        when(kubeConfigHelper.getBatchV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.Job);
        V1Job job = new V1Job().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        BatchV1Api.APIlistJobForAllNamespacesRequest listAll = mock(BatchV1Api.APIlistJobForAllNamespacesRequest.class);
        V1JobList allList = new V1JobList();
        when(api.listJobForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.Job.name(), null)));

        BatchV1Api.APIlistNamespacedJobRequest listNs = mock(BatchV1Api.APIlistNamespacedJobRequest.class);
        V1JobList nsList = new V1JobList();
        when(api.listNamespacedJob("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        BatchV1Api.APIreadNamespacedJobRequest readReq = mock(BatchV1Api.APIreadNamespacedJobRequest.class);
        when(api.readNamespacedJob("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(job);
        assertTrue(impl.yaml(param).contains("p1"));

        BatchV1Api.APIcreateNamespacedJobRequest createReq = mock(BatchV1Api.APIcreateNamespacedJobRequest.class);
        when(api.createNamespacedJob(eq("ns1"), any(V1Job.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(job);
        assertNotNull(impl.create(param));

        BatchV1Api.APIreplaceNamespacedJobRequest replaceReq = mock(BatchV1Api.APIreplaceNamespacedJobRequest.class);
        when(api.replaceNamespacedJob(eq("p1"), eq("ns1"), any(V1Job.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(job);
        assertNotNull(impl.update(param));

        BatchV1Api.APIdeleteNamespacedJobRequest deleteReq = mock(BatchV1Api.APIdeleteNamespacedJobRequest.class);
        when(api.deleteNamespacedJob("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    // ---------- RbacAuthorizationV1Api 组 ----------

    @Test
    void clusterRoleImplShouldCoverAllOps() throws Exception {
        K8sClusterRoleImpl impl = newImpl(K8sClusterRoleImpl.class);
        RbacAuthorizationV1Api api = mock(RbacAuthorizationV1Api.class);
        when(kubeConfigHelper.getRbacAuthorizationV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.ClusterRole);
        io.kubernetes.client.openapi.models.V1ClusterRole role =
                new io.kubernetes.client.openapi.models.V1ClusterRole().metadata(new V1ObjectMeta().name("p1"));

        RbacAuthorizationV1Api.APIlistClusterRoleRequest listReq = mock(RbacAuthorizationV1Api.APIlistClusterRoleRequest.class);
        io.kubernetes.client.openapi.models.V1ClusterRoleList list = new io.kubernetes.client.openapi.models.V1ClusterRoleList();
        when(api.listClusterRole()).thenReturn(listReq);
        when(listReq.execute()).thenReturn(list);
        assertSame(list, impl.list(param));

        RbacAuthorizationV1Api.APIreadClusterRoleRequest readReq = mock(RbacAuthorizationV1Api.APIreadClusterRoleRequest.class);
        when(api.readClusterRole("p1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(role);
        assertTrue(impl.yaml(param).contains("p1"));

        RbacAuthorizationV1Api.APIcreateClusterRoleRequest createReq = mock(RbacAuthorizationV1Api.APIcreateClusterRoleRequest.class);
        when(api.createClusterRole(any(io.kubernetes.client.openapi.models.V1ClusterRole.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(role);
        assertNotNull(impl.create(param));

        RbacAuthorizationV1Api.APIreplaceClusterRoleRequest replaceReq = mock(RbacAuthorizationV1Api.APIreplaceClusterRoleRequest.class);
        when(api.replaceClusterRole(eq("p1"), any(io.kubernetes.client.openapi.models.V1ClusterRole.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(role);
        assertNotNull(impl.update(param));

        RbacAuthorizationV1Api.APIdeleteClusterRoleRequest deleteReq = mock(RbacAuthorizationV1Api.APIdeleteClusterRoleRequest.class);
        when(api.deleteClusterRole("p1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void clusterRoleBindingImplShouldCoverAllOps() throws Exception {
        K8sClusterRoleBindingImpl impl = newImpl(K8sClusterRoleBindingImpl.class);
        RbacAuthorizationV1Api api = mock(RbacAuthorizationV1Api.class);
        when(kubeConfigHelper.getRbacAuthorizationV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.ClusterRoleBinding);
        io.kubernetes.client.openapi.models.V1ClusterRoleBinding binding =
                new io.kubernetes.client.openapi.models.V1ClusterRoleBinding().metadata(new V1ObjectMeta().name("p1"));

        RbacAuthorizationV1Api.APIlistClusterRoleBindingRequest listReq = mock(RbacAuthorizationV1Api.APIlistClusterRoleBindingRequest.class);
        io.kubernetes.client.openapi.models.V1ClusterRoleBindingList list = new io.kubernetes.client.openapi.models.V1ClusterRoleBindingList();
        when(api.listClusterRoleBinding()).thenReturn(listReq);
        when(listReq.execute()).thenReturn(list);
        assertSame(list, impl.list(param));

        RbacAuthorizationV1Api.APIreadClusterRoleBindingRequest readReq = mock(RbacAuthorizationV1Api.APIreadClusterRoleBindingRequest.class);
        when(api.readClusterRoleBinding("p1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(binding);
        assertTrue(impl.yaml(param).contains("p1"));

        RbacAuthorizationV1Api.APIcreateClusterRoleBindingRequest createReq = mock(RbacAuthorizationV1Api.APIcreateClusterRoleBindingRequest.class);
        when(api.createClusterRoleBinding(any(io.kubernetes.client.openapi.models.V1ClusterRoleBinding.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(binding);
        assertNotNull(impl.create(param));

        RbacAuthorizationV1Api.APIreplaceClusterRoleBindingRequest replaceReq = mock(RbacAuthorizationV1Api.APIreplaceClusterRoleBindingRequest.class);
        when(api.replaceClusterRoleBinding(eq("p1"), any(io.kubernetes.client.openapi.models.V1ClusterRoleBinding.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(binding);
        assertNotNull(impl.update(param));

        RbacAuthorizationV1Api.APIdeleteClusterRoleBindingRequest deleteReq = mock(RbacAuthorizationV1Api.APIdeleteClusterRoleBindingRequest.class);
        when(api.deleteClusterRoleBinding("p1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void roleImplShouldCoverAllOps() throws Exception {
        K8sRoleImpl impl = newImpl(K8sRoleImpl.class);
        RbacAuthorizationV1Api api = mock(RbacAuthorizationV1Api.class);
        when(kubeConfigHelper.getRbacAuthorizationV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.Role);
        V1Role role = new V1Role().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        RbacAuthorizationV1Api.APIlistRoleForAllNamespacesRequest listAll = mock(RbacAuthorizationV1Api.APIlistRoleForAllNamespacesRequest.class);
        V1RoleList allList = new V1RoleList();
        when(api.listRoleForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.Role.name(), null)));

        RbacAuthorizationV1Api.APIlistNamespacedRoleRequest listNs = mock(RbacAuthorizationV1Api.APIlistNamespacedRoleRequest.class);
        V1RoleList nsList = new V1RoleList();
        when(api.listNamespacedRole("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        RbacAuthorizationV1Api.APIreadNamespacedRoleRequest readReq = mock(RbacAuthorizationV1Api.APIreadNamespacedRoleRequest.class);
        when(api.readNamespacedRole("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(role);
        assertTrue(impl.yaml(param).contains("p1"));

        RbacAuthorizationV1Api.APIcreateNamespacedRoleRequest createReq = mock(RbacAuthorizationV1Api.APIcreateNamespacedRoleRequest.class);
        when(api.createNamespacedRole(eq("ns1"), any(V1Role.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(role);
        assertNotNull(impl.create(param));

        RbacAuthorizationV1Api.APIreplaceNamespacedRoleRequest replaceReq = mock(RbacAuthorizationV1Api.APIreplaceNamespacedRoleRequest.class);
        when(api.replaceNamespacedRole(eq("p1"), eq("ns1"), any(V1Role.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(role);
        assertNotNull(impl.update(param));

        RbacAuthorizationV1Api.APIdeleteNamespacedRoleRequest deleteReq = mock(RbacAuthorizationV1Api.APIdeleteNamespacedRoleRequest.class);
        when(api.deleteNamespacedRole("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void roleBindingImplShouldCoverAllOps() throws Exception {
        K8sRoleBindingImpl impl = newImpl(K8sRoleBindingImpl.class);
        RbacAuthorizationV1Api api = mock(RbacAuthorizationV1Api.class);
        when(kubeConfigHelper.getRbacAuthorizationV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.RoleBinding);
        V1RoleBinding binding = new V1RoleBinding().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        RbacAuthorizationV1Api.APIlistRoleBindingForAllNamespacesRequest listAll = mock(RbacAuthorizationV1Api.APIlistRoleBindingForAllNamespacesRequest.class);
        V1RoleBindingList allList = new V1RoleBindingList();
        when(api.listRoleBindingForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.RoleBinding.name(), null)));

        RbacAuthorizationV1Api.APIlistNamespacedRoleBindingRequest listNs = mock(RbacAuthorizationV1Api.APIlistNamespacedRoleBindingRequest.class);
        V1RoleBindingList nsList = new V1RoleBindingList();
        when(api.listNamespacedRoleBinding("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        RbacAuthorizationV1Api.APIreadNamespacedRoleBindingRequest readReq = mock(RbacAuthorizationV1Api.APIreadNamespacedRoleBindingRequest.class);
        when(api.readNamespacedRoleBinding("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(binding);
        assertTrue(impl.yaml(param).contains("p1"));

        RbacAuthorizationV1Api.APIcreateNamespacedRoleBindingRequest createReq = mock(RbacAuthorizationV1Api.APIcreateNamespacedRoleBindingRequest.class);
        when(api.createNamespacedRoleBinding(eq("ns1"), any(V1RoleBinding.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(binding);
        assertNotNull(impl.create(param));

        RbacAuthorizationV1Api.APIreplaceNamespacedRoleBindingRequest replaceReq = mock(RbacAuthorizationV1Api.APIreplaceNamespacedRoleBindingRequest.class);
        when(api.replaceNamespacedRoleBinding(eq("p1"), eq("ns1"), any(V1RoleBinding.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(binding);
        assertNotNull(impl.update(param));

        RbacAuthorizationV1Api.APIdeleteNamespacedRoleBindingRequest deleteReq = mock(RbacAuthorizationV1Api.APIdeleteNamespacedRoleBindingRequest.class);
        when(api.deleteNamespacedRoleBinding("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    // ---------- NetworkingV1Api / PolicyV1Api 组 ----------

    @Test
    void ingressImplShouldCoverAllOps() throws Exception {
        K8sIngressImpl impl = newImpl(K8sIngressImpl.class);
        NetworkingV1Api api = mock(NetworkingV1Api.class);
        when(kubeConfigHelper.getNetworkingV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.Ingress);
        V1Ingress ingress = new V1Ingress().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        NetworkingV1Api.APIlistIngressForAllNamespacesRequest listAll = mock(NetworkingV1Api.APIlistIngressForAllNamespacesRequest.class);
        V1IngressList allList = new V1IngressList();
        when(api.listIngressForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.Ingress.name(), null)));

        NetworkingV1Api.APIlistNamespacedIngressRequest listNs = mock(NetworkingV1Api.APIlistNamespacedIngressRequest.class);
        V1IngressList nsList = new V1IngressList();
        when(api.listNamespacedIngress("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        NetworkingV1Api.APIreadNamespacedIngressRequest readReq = mock(NetworkingV1Api.APIreadNamespacedIngressRequest.class);
        when(api.readNamespacedIngress("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(ingress);
        assertTrue(impl.yaml(param).contains("p1"));

        NetworkingV1Api.APIcreateNamespacedIngressRequest createReq = mock(NetworkingV1Api.APIcreateNamespacedIngressRequest.class);
        when(api.createNamespacedIngress(eq("ns1"), any(V1Ingress.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(ingress);
        assertNotNull(impl.create(param));

        NetworkingV1Api.APIreplaceNamespacedIngressRequest replaceReq = mock(NetworkingV1Api.APIreplaceNamespacedIngressRequest.class);
        when(api.replaceNamespacedIngress(eq("p1"), eq("ns1"), any(V1Ingress.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(ingress);
        assertNotNull(impl.update(param));

        NetworkingV1Api.APIdeleteNamespacedIngressRequest deleteReq = mock(NetworkingV1Api.APIdeleteNamespacedIngressRequest.class);
        when(api.deleteNamespacedIngress("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void networkPolicyImplShouldCoverAllOps() throws Exception {
        K8sNetworkPolicyImpl impl = newImpl(K8sNetworkPolicyImpl.class);
        NetworkingV1Api api = mock(NetworkingV1Api.class);
        when(kubeConfigHelper.getNetworkingV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.NetworkPolicy);
        V1NetworkPolicy policy = new V1NetworkPolicy().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        NetworkingV1Api.APIlistNetworkPolicyForAllNamespacesRequest listAll = mock(NetworkingV1Api.APIlistNetworkPolicyForAllNamespacesRequest.class);
        V1NetworkPolicyList allList = new V1NetworkPolicyList();
        when(api.listNetworkPolicyForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.NetworkPolicy.name(), null)));

        NetworkingV1Api.APIlistNamespacedNetworkPolicyRequest listNs = mock(NetworkingV1Api.APIlistNamespacedNetworkPolicyRequest.class);
        V1NetworkPolicyList nsList = new V1NetworkPolicyList();
        when(api.listNamespacedNetworkPolicy("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        NetworkingV1Api.APIreadNamespacedNetworkPolicyRequest readReq = mock(NetworkingV1Api.APIreadNamespacedNetworkPolicyRequest.class);
        when(api.readNamespacedNetworkPolicy("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(policy);
        assertTrue(impl.yaml(param).contains("p1"));

        NetworkingV1Api.APIcreateNamespacedNetworkPolicyRequest createReq = mock(NetworkingV1Api.APIcreateNamespacedNetworkPolicyRequest.class);
        when(api.createNamespacedNetworkPolicy(eq("ns1"), any(V1NetworkPolicy.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(policy);
        assertNotNull(impl.create(param));

        NetworkingV1Api.APIreplaceNamespacedNetworkPolicyRequest replaceReq = mock(NetworkingV1Api.APIreplaceNamespacedNetworkPolicyRequest.class);
        when(api.replaceNamespacedNetworkPolicy(eq("p1"), eq("ns1"), any(V1NetworkPolicy.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(policy);
        assertNotNull(impl.update(param));

        NetworkingV1Api.APIdeleteNamespacedNetworkPolicyRequest deleteReq = mock(NetworkingV1Api.APIdeleteNamespacedNetworkPolicyRequest.class);
        when(api.deleteNamespacedNetworkPolicy("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void podDisruptionBudgetImplShouldCoverAllOps() throws Exception {
        K8sPodDisruptionBudgetImpl impl = newImpl(K8sPodDisruptionBudgetImpl.class);
        PolicyV1Api api = mock(PolicyV1Api.class);
        when(kubeConfigHelper.getPolicyV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.PodDisruptionBudget);
        V1PodDisruptionBudget budget = new V1PodDisruptionBudget().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        PolicyV1Api.APIlistPodDisruptionBudgetForAllNamespacesRequest listAll = mock(PolicyV1Api.APIlistPodDisruptionBudgetForAllNamespacesRequest.class);
        V1PodDisruptionBudgetList allList = new V1PodDisruptionBudgetList();
        when(api.listPodDisruptionBudgetForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.PodDisruptionBudget.name(), null)));

        PolicyV1Api.APIlistNamespacedPodDisruptionBudgetRequest listNs = mock(PolicyV1Api.APIlistNamespacedPodDisruptionBudgetRequest.class);
        V1PodDisruptionBudgetList nsList = new V1PodDisruptionBudgetList();
        when(api.listNamespacedPodDisruptionBudget("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        PolicyV1Api.APIreadNamespacedPodDisruptionBudgetRequest readReq = mock(PolicyV1Api.APIreadNamespacedPodDisruptionBudgetRequest.class);
        when(api.readNamespacedPodDisruptionBudget("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(budget);
        assertTrue(impl.yaml(param).contains("p1"));

        PolicyV1Api.APIcreateNamespacedPodDisruptionBudgetRequest createReq = mock(PolicyV1Api.APIcreateNamespacedPodDisruptionBudgetRequest.class);
        when(api.createNamespacedPodDisruptionBudget(eq("ns1"), any(V1PodDisruptionBudget.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(budget);
        assertNotNull(impl.create(param));

        PolicyV1Api.APIreplaceNamespacedPodDisruptionBudgetRequest replaceReq = mock(PolicyV1Api.APIreplaceNamespacedPodDisruptionBudgetRequest.class);
        when(api.replaceNamespacedPodDisruptionBudget(eq("p1"), eq("ns1"), any(V1PodDisruptionBudget.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(budget);
        assertNotNull(impl.update(param));

        PolicyV1Api.APIdeleteNamespacedPodDisruptionBudgetRequest deleteReq = mock(PolicyV1Api.APIdeleteNamespacedPodDisruptionBudgetRequest.class);
        when(api.deleteNamespacedPodDisruptionBudget("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    // ---------- DiscoveryV1Api / ApiextensionsV1Api 组 ----------

    @Test
    void endpointSliceImplShouldCoverAllOps() throws Exception {
        K8sEndpointSliceImpl impl = newImpl(K8sEndpointSliceImpl.class);
        DiscoveryV1Api api = mock(DiscoveryV1Api.class);
        when(kubeConfigHelper.getDiscoveryV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.EndpointSlice);
        V1EndpointSlice slice = new V1EndpointSlice().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        DiscoveryV1Api.APIlistEndpointSliceForAllNamespacesRequest listAll = mock(DiscoveryV1Api.APIlistEndpointSliceForAllNamespacesRequest.class);
        V1EndpointSliceList allList = new V1EndpointSliceList();
        when(api.listEndpointSliceForAllNamespaces()).thenReturn(listAll);
        when(listAll.execute()).thenReturn(allList);
        assertSame(allList, impl.list(paramIn(Kind.EndpointSlice.name(), null)));

        DiscoveryV1Api.APIlistNamespacedEndpointSliceRequest listNs = mock(DiscoveryV1Api.APIlistNamespacedEndpointSliceRequest.class);
        V1EndpointSliceList nsList = new V1EndpointSliceList();
        when(api.listNamespacedEndpointSlice("ns1")).thenReturn(listNs);
        when(listNs.execute()).thenReturn(nsList);
        assertSame(nsList, impl.list(param));

        DiscoveryV1Api.APIreadNamespacedEndpointSliceRequest readReq = mock(DiscoveryV1Api.APIreadNamespacedEndpointSliceRequest.class);
        when(api.readNamespacedEndpointSlice("p1", "ns1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(slice);
        assertTrue(impl.yaml(param).contains("p1"));

        DiscoveryV1Api.APIcreateNamespacedEndpointSliceRequest createReq = mock(DiscoveryV1Api.APIcreateNamespacedEndpointSliceRequest.class);
        when(api.createNamespacedEndpointSlice(eq("ns1"), any(V1EndpointSlice.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(slice);
        assertNotNull(impl.create(param));

        DiscoveryV1Api.APIreplaceNamespacedEndpointSliceRequest replaceReq = mock(DiscoveryV1Api.APIreplaceNamespacedEndpointSliceRequest.class);
        when(api.replaceNamespacedEndpointSlice(eq("p1"), eq("ns1"), any(V1EndpointSlice.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(slice);
        assertNotNull(impl.update(param));

        DiscoveryV1Api.APIdeleteNamespacedEndpointSliceRequest deleteReq = mock(DiscoveryV1Api.APIdeleteNamespacedEndpointSliceRequest.class);
        when(api.deleteNamespacedEndpointSlice("p1", "ns1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }

    @Test
    void customResourceDefinitionImplShouldCoverAllOps() throws Exception {
        K8sCustomResourceDefinitionImpl impl = newImpl(K8sCustomResourceDefinitionImpl.class);
        ApiextensionsV1Api api = mock(ApiextensionsV1Api.class);
        when(kubeConfigHelper.getApiextensionsV1Api("c1")).thenReturn(api);
        K8sParam param = param(Kind.CustomResourceDefinition);
        V1CustomResourceDefinition crd = new V1CustomResourceDefinition().metadata(new V1ObjectMeta().name("p1").namespace("ns1"));

        ApiextensionsV1Api.APIlistCustomResourceDefinitionRequest listReq = mock(ApiextensionsV1Api.APIlistCustomResourceDefinitionRequest.class);
        V1CustomResourceDefinitionList list = new V1CustomResourceDefinitionList();
        when(api.listCustomResourceDefinition()).thenReturn(listReq);
        when(listReq.execute()).thenReturn(list);
        assertSame(list, impl.list(param));

        ApiextensionsV1Api.APIreadCustomResourceDefinitionRequest readReq = mock(ApiextensionsV1Api.APIreadCustomResourceDefinitionRequest.class);
        when(api.readCustomResourceDefinition("p1")).thenReturn(readReq);
        when(readReq.execute()).thenReturn(crd);
        assertTrue(impl.yaml(param).contains("p1"));

        ApiextensionsV1Api.APIcreateCustomResourceDefinitionRequest createReq = mock(ApiextensionsV1Api.APIcreateCustomResourceDefinitionRequest.class);
        when(api.createCustomResourceDefinition(any(V1CustomResourceDefinition.class))).thenReturn(createReq);
        when(createReq.execute()).thenReturn(crd);
        assertNotNull(impl.create(param));

        ApiextensionsV1Api.APIreplaceCustomResourceDefinitionRequest replaceReq = mock(ApiextensionsV1Api.APIreplaceCustomResourceDefinitionRequest.class);
        when(api.replaceCustomResourceDefinition(eq("p1"), any(V1CustomResourceDefinition.class))).thenReturn(replaceReq);
        when(replaceReq.execute()).thenReturn(crd);
        assertNotNull(impl.update(param));

        ApiextensionsV1Api.APIdeleteCustomResourceDefinitionRequest deleteReq = mock(ApiextensionsV1Api.APIdeleteCustomResourceDefinitionRequest.class);
        when(api.deleteCustomResourceDefinition("p1")).thenReturn(deleteReq);
        when(deleteReq.execute()).thenReturn(new V1Status());
        assertNotNull(impl.delete(param));
    }
}
