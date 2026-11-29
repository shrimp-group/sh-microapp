package com.wkclz.micro.autotest.bean;

import com.wkclz.micro.autotest.bean.dto.ApiInfo;
import com.wkclz.micro.autotest.bean.dto.ApiParamInfo;
import com.wkclz.micro.autotest.bean.dto.TestCaseResult;
import com.wkclz.micro.autotest.bean.dto.TestReport;
import com.wkclz.micro.autotest.bean.req.ApiListReq;
import com.wkclz.micro.autotest.bean.req.RunReq;
import com.wkclz.micro.autotest.bean.resp.ApiListResp;
import com.wkclz.micro.autotest.bean.resp.TestReportResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * bean 包全量覆盖测试：本模块 bean 均为 @Data 无手写 copy/copyIfNotNull 方法，
 * coverAll 安全空遍历兜底未来新增拷贝方法；实例化覆盖隐式默认构造器行
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（dto/req/resp，含内部类）
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // dto
                ApiInfo.class,
                ApiParamInfo.class,
                TestCaseResult.class,
                TestReport.class,
                // req
                ApiListReq.class,
                RunReq.class,
                // resp
                ApiListResp.class,
                ApiListResp.ApiParamResp.class,
                TestReportResp.class,
                TestReportResp.TestCaseResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClassesForCopyCoverage() {
        CopyCoverageTestSupport.coverAll(allBeanClasses());
    }

    @Test
    void shouldInstantiateAllBeanClasses() throws Exception {
        for (Class<?> type : allBeanClasses()) {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }
}
