package com.wkclz.micro.ds.manager.bean;

import com.wkclz.micro.ds.client.bean.dto.DsOptionDto;
import com.wkclz.micro.ds.client.bean.dto.DsParam;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.manager.bean.req.DsSourceCreateReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceInfoReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourcePageReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceRemoveReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceTestReq;
import com.wkclz.micro.ds.manager.bean.req.DsSourceUpdateReq;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceCreateResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceOptionResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourcePageResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceResp;
import com.wkclz.micro.ds.manager.bean.resp.DsSourceTestResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * bean 包拷贝方法覆盖测试：Req/Resp 无手写同类型 copy/copyIfNotNull，由 coverAll 遍历与实例化检查兜底；
 * Resp 的 copy(source) 胶水方法显式断言
 */
class BeanCopyCoverageTest {

    @Test
    void shouldEnumerateAndInstantiateAllBeanClasses() throws Exception {
        List<Class<?>> beanClasses = List.of(
                DsSourcePageReq.class,
                DsSourceInfoReq.class,
                DsSourceCreateReq.class,
                DsSourceUpdateReq.class,
                DsSourceRemoveReq.class,
                DsSourceTestReq.class,
                DsSourceResp.class,
                DsSourcePageResp.class,
                DsSourceOptionResp.class,
                DsSourceCreateResp.class,
                DsSourceTestResp.class
        );
        CopyCoverageTestSupport.coverAll(beanClasses);
        for (Class<?> type : beanClasses) {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }

    @Test
    void respCopyShouldCopyEntityFieldsOnly() {
        // 实体 → 分页/详情 Resp：同名基础字段拷贝，connectParams 类型不同不拷贝，password 不暴露
        DsSource ds = new DsSource();
        ds.setId(1L);
        ds.setDsCode("a_db");
        ds.setDsName("订单库");
        ds.setPort(3306);
        ds.setPassword("ENC(a)");
        ds.setConnectParams("[{\"key\":\"useSSL\",\"value\":\"false\"}]");

        DsSourceResp resp = DsSourceResp.copy(ds);
        assertEquals(1L, resp.getId());
        assertEquals("a_db", resp.getDsCode());
        assertEquals("订单库", resp.getDsName());
        assertEquals(3306, resp.getPort());
        assertNull(resp.getConnectParams());
        assertNull(resp.getJdbcUrl());

        DsSourcePageResp pageResp = DsSourcePageResp.copy(ds);
        assertEquals("a_db", pageResp.getDsCode());
        assertNull(pageResp.getPooled());
    }

    @Test
    void optionRespCopyShouldCopyDto() {
        DsOptionDto dto = new DsOptionDto();
        dto.setDsCode("a_db");
        dto.setDsName("订单库");
        dto.setReadonly(1);

        DsSourceOptionResp resp = DsSourceOptionResp.copy(dto);

        assertEquals("a_db", resp.getDsCode());
        assertEquals("订单库", resp.getDsName());
        assertEquals(1, resp.getReadonly());
    }

    @Test
    void createRespCopyShouldCopyIdAndCode() {
        DsSource ds = new DsSource();
        ds.setId(7L);
        ds.setDsCode("ds_abc123");
        ds.setDsName("订单库");

        DsSourceCreateResp resp = DsSourceCreateResp.copy(ds);

        assertEquals(7L, resp.getId());
        assertEquals("ds_abc123", resp.getDsCode());
    }

    @Test
    void reqShouldBindConnectParams() {
        // Req 的 connectParams 为参数列表，可直接持有 DsParam
        DsSourceCreateReq req = new DsSourceCreateReq();
        req.setConnectParams(List.of(new DsParam("useSSL", "false")));
        assertEquals("useSSL", req.getConnectParams().get(0).getKey());
    }

}
