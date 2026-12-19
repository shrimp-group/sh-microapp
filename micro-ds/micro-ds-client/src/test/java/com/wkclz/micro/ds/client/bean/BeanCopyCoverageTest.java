package com.wkclz.micro.ds.client.bean;

import com.wkclz.micro.ds.client.bean.dto.DsParam;
import com.wkclz.micro.ds.client.bean.entity.DsSource;
import com.wkclz.micro.ds.client.bean.enums.DsReadonlyEnum;
import com.wkclz.micro.ds.client.bean.enums.DsStatusEnum;
import com.wkclz.micro.ds.client.bean.enums.DsTypeEnum;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * bean 包拷贝方法覆盖测试：手写 copy/copyIfNotNull 由 CopyCoverageTestSupport 通用断言，枚举取值显式校验
 */
class BeanCopyCoverageTest {

    @Test
    void shouldCoverCopyMethodsAndInstantiateBeans() throws Exception {
        List<Class<?>> beanClasses = List.of(DsSource.class, DsParam.class);
        CopyCoverageTestSupport.coverAll(beanClasses);
        for (Class<?> type : beanClasses) {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }

    @Test
    void dsParamCopyShouldHandleNullArgs() {
        assertNotNull(DsParam.copy(null, null));
        DsParam given = new DsParam("k", "v");
        DsParam target = DsParam.copy(new DsParam("a", "b"), null);
        assertEquals("a", target.getKey());
        assertEquals("b", target.getValue());
        assertEquals("k", DsParam.copy(null, given).getKey());
    }

    @Test
    void dsSourceCopyShouldHandleNullArgs() {
        assertNotNull(DsSource.copy(null, null));
        assertNotNull(DsSource.copyIfNotNull(null, null));
    }

    @Test
    void enumsShouldExposeCodeAndDriver() {
        assertEquals(1, DsStatusEnum.ENABLE.getCode());
        assertEquals("启用", DsStatusEnum.ENABLE.getDesc());
        assertEquals(0, DsStatusEnum.DISABLE.getCode());
        assertEquals("停用", DsStatusEnum.DISABLE.getDesc());
        assertEquals(1, DsReadonlyEnum.READONLY.getCode());
        assertEquals("只读", DsReadonlyEnum.READONLY.getDesc());
        assertEquals(0, DsReadonlyEnum.READ_WRITE.getCode());
        assertEquals("读写", DsReadonlyEnum.READ_WRITE.getDesc());
        assertEquals("com.mysql.cj.jdbc.Driver", DsTypeEnum.MYSQL.getDriverClassName());
        assertEquals("jdbc:mysql://", DsTypeEnum.MYSQL.getUrlPrefix());
        assertSame(DsTypeEnum.MYSQL, DsTypeEnum.of("mysql"));
    }

}
