package com.wkclz.micro.k8s.rest;

import com.wkclz.core.base.PageData;
import com.wkclz.core.base.R;
import com.wkclz.micro.k8s.bean.entity.K8sConfig;
import com.wkclz.micro.k8s.bean.req.K8sConfigCreateReq;
import com.wkclz.micro.k8s.bean.req.K8sConfigInfoReq;
import com.wkclz.micro.k8s.bean.req.K8sConfigPageReq;
import com.wkclz.micro.k8s.bean.req.K8sConfigRemoveReq;
import com.wkclz.micro.k8s.bean.req.K8sConfigUpdateReq;
import com.wkclz.micro.k8s.bean.resp.K8sConfigResp;
import com.wkclz.micro.k8s.service.K8sConfigService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class K8sConfigRestTest {

    @Mock
    private K8sConfigService k8sConfigService;

    @InjectMocks
    private K8sConfigRest rest;

    private K8sConfig config() {
        K8sConfig config = new K8sConfig();
        config.setId(1L);
        config.setClusterName("c1");
        config.setKubeConfig("kube");
        return config;
    }

    @Test
    void configPageShouldConvertToRespPage() {
        PageData<K8sConfig> page = PageData.of(List.of(config()), 1L, 1L, 10L);
        when(k8sConfigService.getClusterPage(argThat(e -> "c1".equals(e.getClusterName())))).thenReturn(page);

        K8sConfigPageReq req = new K8sConfigPageReq();
        req.setClusterName("c1");

        R<PageData<K8sConfigResp>> result = rest.configPage(req);

        assertNotNull(result.getData());
        assertEquals(1L, result.getData().getTotal());
        assertEquals("c1", result.getData().getRecords().get(0).getClusterName());
    }

    @Test
    void configInfoShouldConvertEntityToResp() {
        when(k8sConfigService.selectById(1L)).thenReturn(config());

        K8sConfigInfoReq req = new K8sConfigInfoReq();
        req.setId(1L);

        R<K8sConfigResp> result = rest.configInfo(req);

        assertNotNull(result.getData());
        assertEquals("c1", result.getData().getClusterName());
        assertEquals("kube", result.getData().getKubeConfig());
    }

    @Test
    void configCreateShouldDelegateAndConvert() {
        when(k8sConfigService.create(argThat(e -> "c1".equals(e.getClusterName())))).thenReturn(config());

        K8sConfigCreateReq req = new K8sConfigCreateReq();
        req.setClusterName("c1");
        req.setKubeConfig("kube");

        R<K8sConfigResp> result = rest.configCreate(req);

        assertEquals("c1", result.getData().getClusterName());
    }

    @Test
    void configUpdateShouldDelegateAndConvert() {
        when(k8sConfigService.update(argThat(e -> "c1".equals(e.getClusterName())))).thenReturn(config());

        K8sConfigUpdateReq req = new K8sConfigUpdateReq();
        req.setId(1L);
        req.setClusterName("c1");
        req.setKubeConfig("kube");

        R<K8sConfigResp> result = rest.configUpdate(req);

        assertEquals("c1", result.getData().getClusterName());
    }

    @Test
    void configRemoveShouldDeleteById() {
        K8sConfigRemoveReq req = new K8sConfigRemoveReq();
        req.setId(1L);
        when(k8sConfigService.deleteById(1L)).thenReturn(1);

        R<Integer> result = rest.configRemove(req);

        assertEquals(1, result.getData());
        verify(k8sConfigService).deleteById(1L);
    }

    @Test
    void configOptionsShouldReturnClusterNames() {
        when(k8sConfigService.getClusterOptions()).thenReturn(List.of("c1", "c2"));

        R<List<String>> result = rest.configOptions();

        assertEquals(List.of("c1", "c2"), result.getData());
    }
}
