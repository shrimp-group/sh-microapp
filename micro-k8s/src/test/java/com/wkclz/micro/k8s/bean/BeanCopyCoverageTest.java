package com.wkclz.micro.k8s.bean;

import com.wkclz.micro.k8s.bean.entity.K8sConfig;
import com.wkclz.micro.k8s.bean.kube.Kind;
import com.wkclz.micro.k8s.bean.kube.K8sParam;
import com.wkclz.micro.k8s.bean.req.K8sClusterReq;
import com.wkclz.micro.k8s.bean.req.K8sConfigCreateReq;
import com.wkclz.micro.k8s.bean.req.K8sConfigInfoReq;
import com.wkclz.micro.k8s.bean.req.K8sConfigPageReq;
import com.wkclz.micro.k8s.bean.req.K8sConfigRemoveReq;
import com.wkclz.micro.k8s.bean.req.K8sConfigUpdateReq;
import com.wkclz.micro.k8s.bean.req.K8sKindCreateReq;
import com.wkclz.micro.k8s.bean.req.K8sKindDeleteReq;
import com.wkclz.micro.k8s.bean.req.K8sKindListReq;
import com.wkclz.micro.k8s.bean.req.K8sKindUpdateReq;
import com.wkclz.micro.k8s.bean.req.K8sKindYamlReq;
import com.wkclz.micro.k8s.bean.req.K8sPodLogReq;
import com.wkclz.micro.k8s.bean.resp.K8sConfigResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * bean 包全量覆盖测试：Req/Resp/K8sParam 无手写拷贝方法，经 CopyCoverageTestSupport 安全空遍历；
 * K8sConfig 的 copy/copyIfNotNull 全字段（含 BaseEntity 字段）在此逐一断言。
 */
class BeanCopyCoverageTest {

    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                K8sConfig.class,
                // kube
                K8sParam.class,
                Kind.class,
                // req
                K8sClusterReq.class,
                K8sConfigCreateReq.class,
                K8sConfigInfoReq.class,
                K8sConfigPageReq.class,
                K8sConfigRemoveReq.class,
                K8sConfigUpdateReq.class,
                K8sKindCreateReq.class,
                K8sKindDeleteReq.class,
                K8sKindListReq.class,
                K8sKindUpdateReq.class,
                K8sKindYamlReq.class,
                K8sPodLogReq.class,
                // resp
                K8sConfigResp.class
        );
    }

    @Test
    void shouldCoverAllBeanCopyMethods() {
        // 非实体类无手写 copy 方法，安全遍历；K8sConfig 拷贝断言见下方专项用例
        CopyCoverageTestSupport.coverAll(allBeanClasses().stream()
                .filter(type -> !K8sConfig.class.equals(type))
                .toList());
    }

    @Test
    void k8sConfigCopyShouldCoverAllBranches() {
        K8sConfig source = filledConfig();
        // 全量拷贝：target 为 null 时方法内自动创建
        K8sConfig copied = K8sConfig.copy(source, null);
        assertNotNull(copied);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getClusterName(), copied.getClusterName());
        assertEquals(source.getKubeConfig(), copied.getKubeConfig());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateTime(), copied.getCreateTime());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateTime(), copied.getUpdateTime());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        // source 为 null：直接返回 target
        K8sConfig target = new K8sConfig();
        assertSame(target, K8sConfig.copy(null, target));

        // 增量拷贝：全非 null 字段全部覆盖
        K8sConfig incrementalTarget = new K8sConfig();
        K8sConfig.copyIfNotNull(filledConfig(), incrementalTarget);
        assertEquals(source.getClusterName(), incrementalTarget.getClusterName());
        assertEquals(source.getKubeConfig(), incrementalTarget.getKubeConfig());
        assertEquals(source.getVersion(), incrementalTarget.getVersion());

        // 增量拷贝：source 全字段为 null 时目标保持原值
        K8sConfig keepTarget = filledConfig();
        K8sConfig same = K8sConfig.copyIfNotNull(new K8sConfig(), keepTarget);
        assertSame(keepTarget, same);
        assertEquals("cluster-1", keepTarget.getClusterName());
        assertEquals("kube-config", keepTarget.getKubeConfig());

        // 增量拷贝：target 为 null 时方法内自动创建
        K8sConfig autoTarget = K8sConfig.copyIfNotNull(filledConfig(), null);
        assertNotNull(autoTarget);
        assertEquals("cluster-1", autoTarget.getClusterName());

        // 增量拷贝：source 为 null 时直接返回 target
        K8sConfig nullSourceTarget = new K8sConfig();
        assertSame(nullSourceTarget, K8sConfig.copyIfNotNull(null, nullSourceTarget));
    }

    @Test
    void kindShouldExposeDescription() {
        for (Kind kind : Kind.values()) {
            assertNotNull(kind.getDesc(), kind.name() + " desc should not be null");
            assertEquals(kind, Kind.valueOf(kind.name()));
        }
    }

    private K8sConfig filledConfig() {
        K8sConfig config = new K8sConfig();
        config.setId(1L);
        config.setClusterName("cluster-1");
        config.setKubeConfig("kube-config");
        config.setTenantCode("T001");
        config.setSort(1);
        config.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        config.setCreateBy("admin");
        config.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        config.setUpdateBy("ops");
        config.setRemark("remark");
        config.setVersion(3);
        return config;
    }
}
