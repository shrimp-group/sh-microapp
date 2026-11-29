package com.wkclz.micro.k8s.custom;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.k8s.bean.kube.K8sParam;
import com.wkclz.micro.k8s.custom.impl.K8sHorizontalPodAutoscalerImpl;
import com.wkclz.micro.k8s.custom.impl.K8sPersistentVolumeImpl;
import com.wkclz.micro.k8s.custom.impl.K8sPodSecurityPolicyImpl;
import com.wkclz.micro.k8s.custom.impl.K8sPriorityClassImpl;
import com.wkclz.micro.k8s.custom.impl.K8sServiceMonitorImpl;
import com.wkclz.micro.k8s.custom.impl.K8sStorageClassImpl;
import com.wkclz.micro.k8s.custom.impl.K8sVolumeImpl;
import com.wkclz.micro.k8s.custom.impl.K8sVolumeSnapshotImpl;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 暂不支持实现的桩类：五个 K8sApi 方法均抛"不支持"校验异常，逐一断言。
 */
class K8sStubImplTest {

    private final List<K8sApi> stubs = List.of(
            new K8sVolumeImpl(),
            new K8sVolumeSnapshotImpl(),
            new K8sStorageClassImpl(),
            new K8sServiceMonitorImpl(),
            new K8sPodSecurityPolicyImpl(),
            new K8sPriorityClassImpl(),
            new K8sPersistentVolumeImpl(),
            new K8sHorizontalPodAutoscalerImpl()
    );

    private K8sParam param() {
        K8sParam param = new K8sParam();
        param.setKind("Volume");
        return param;
    }

    @Test
    void listShouldThrowUnsupported() {
        for (K8sApi stub : stubs) {
            assertThrows(ValidationException.class, () -> stub.list(param()), stub.getClass().getSimpleName());
        }
    }

    @Test
    void yamlShouldThrowUnsupported() {
        for (K8sApi stub : stubs) {
            assertThrows(ValidationException.class, () -> stub.yaml(param()), stub.getClass().getSimpleName());
        }
    }

    @Test
    void createShouldThrowUnsupported() {
        for (K8sApi stub : stubs) {
            assertThrows(ValidationException.class, () -> stub.create(param()), stub.getClass().getSimpleName());
        }
    }

    @Test
    void updateShouldThrowUnsupported() {
        for (K8sApi stub : stubs) {
            assertThrows(ValidationException.class, () -> stub.update(param()), stub.getClass().getSimpleName());
        }
    }

    @Test
    void deleteShouldThrowUnsupported() {
        for (K8sApi stub : stubs) {
            assertThrows(ValidationException.class, () -> stub.delete(param()), stub.getClass().getSimpleName());
        }
    }
}
