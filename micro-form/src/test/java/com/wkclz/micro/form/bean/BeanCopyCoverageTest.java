package com.wkclz.micro.form.bean;

import com.wkclz.core.base.BaseEntity;
import com.wkclz.micro.form.bean.dto.FormCacheDto;
import com.wkclz.micro.form.bean.dto.FormDataDto;
import com.wkclz.micro.form.bean.entity.FormInfo;
import com.wkclz.micro.form.bean.entity.FormData;
import com.wkclz.micro.form.bean.entity.FormField;
import com.wkclz.micro.form.bean.entity.FormVersion;
import com.wkclz.micro.form.bean.req.CommonFormDetailReq;
import com.wkclz.micro.form.bean.req.CommonFormPageReq;
import com.wkclz.micro.form.bean.req.DataPageReq;
import com.wkclz.micro.form.bean.req.DataSubmitReq;
import com.wkclz.micro.form.bean.req.FieldListReq;
import com.wkclz.micro.form.bean.req.FieldSaveReq;
import com.wkclz.micro.form.bean.req.FormInfoCreateReq;
import com.wkclz.micro.form.bean.req.FormInfoInfoReq;
import com.wkclz.micro.form.bean.req.FormInfoPageReq;
import com.wkclz.micro.form.bean.req.FormInfoUpdateReq;
import com.wkclz.micro.form.bean.req.VersionCreateReq;
import com.wkclz.micro.form.bean.req.VersionPageReq;
import com.wkclz.micro.form.bean.resp.CommonFormDetailResp;
import com.wkclz.micro.form.bean.resp.DataInfoResp;
import com.wkclz.micro.form.bean.resp.FormInfoResp;
import com.wkclz.micro.form.bean.resp.VersionResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * bean 包全量覆盖测试：
 * 实体拷贝统一使用 BaseEntity 内置泛型 copy/copyIfNotNull（不再手写，免冗余维护），
 * 本测试覆盖 BaseEntity 泛型拷贝对新实体的可用性与 null 语义，并对全部 bean 类型做实例化检查
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp），供 coverAll 空遍历与实例化检查使用
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                FormInfo.class,
                FormVersion.class,
                FormField.class,
                FormData.class,
                // dto
                FormCacheDto.class,
                FormDataDto.class,
                // req
                CommonFormDetailReq.class,
                CommonFormPageReq.class,
                DataPageReq.class,
                DataSubmitReq.class,
                FieldListReq.class,
                FieldSaveReq.class,
                FormInfoCreateReq.class,
                FormInfoInfoReq.class,
                FormInfoPageReq.class,
                FormInfoUpdateReq.class,
                VersionCreateReq.class,
                VersionPageReq.class,
                // resp
                CommonFormDetailResp.class,
                DataInfoResp.class,
                FormInfoResp.class,
                VersionResp.class
        );
    }

    @Test
    void shouldCoverAllBeanCopyMethods() {
        CopyCoverageTestSupport.coverAll(allBeanClasses());
    }

    @Test
    void shouldInstantiateAllNonEnumBeanClasses() throws Exception {
        List<Class<?>> nonEnumClasses = allBeanClasses().stream()
                .filter(type -> !type.isEnum())
                .toList();
        for (Class<?> type : nonEnumClasses) {
            Constructor<?> ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }

    @Test
    void baseEntityCopyShouldCarryBusinessFields() {
        FormInfo source = new FormInfo();
        source.setFormCode("F001");
        source.setFormName("表单一");

        FormInfo target = BaseEntity.copy(source, new FormInfo());
        assertEquals("F001", target.getFormCode());
        assertEquals("表单一", target.getFormName());

        // copyIfNotNull null 源语义：直接返回 null（BaseEntity 内置约定）
        assertNull(BaseEntity.copyIfNotNull(null, new FormInfo()));
    }

    @Test
    void baseEntityCopyIfNotNullShouldKeepNullFields() {
        FormVersion source = new FormVersion();
        source.setFormCode("F001");
        source.setPublishTime(null);

        FormVersion target = new FormVersion();
        target.setFormCode("F002");
        BaseEntity.copyIfNotNull(source, target);

        assertEquals("F001", target.getFormCode());
        assertNull(target.getPublishTime());
    }

}
