package com.wkclz.micro.fun.bean;

import com.wkclz.micro.fun.bean.dto.FunCategoryDto;
import com.wkclz.micro.fun.bean.dto.FunFunctionDto;
import com.wkclz.micro.fun.bean.entity.FunCategory;
import com.wkclz.micro.fun.bean.entity.FunFunction;
import com.wkclz.micro.fun.bean.req.FunCategoryCreateReq;
import com.wkclz.micro.fun.bean.req.FunCategoryInfoReq;
import com.wkclz.micro.fun.bean.req.FunCategoryListReq;
import com.wkclz.micro.fun.bean.req.FunCategoryUpdateReq;
import com.wkclz.micro.fun.bean.req.FunFunctionCreateReq;
import com.wkclz.micro.fun.bean.req.FunFunctionInfoReq;
import com.wkclz.micro.fun.bean.req.FunFunctionPageReq;
import com.wkclz.micro.fun.bean.req.FunFunctionTestReq;
import com.wkclz.micro.fun.bean.req.FunFunctionUpdateReq;
import com.wkclz.micro.fun.bean.resp.FunCategoryResp;
import com.wkclz.micro.fun.bean.resp.FunCategoryTreeResp;
import com.wkclz.micro.fun.bean.resp.FunFunctionPageResp;
import com.wkclz.micro.fun.bean.resp.FunFunctionResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * bean 包全量覆盖测试：
 * Req/Resp 通过 CopyCoverageTestSupport.coverAll 枚举（无手写拷贝方法时为安全空遍历）；
 * 2 个实体的手写 copy/copyIfNotNull 需覆盖 target/source 为 null 分支及父类字段拷贝行，
 * 与 CopyCoverageTestSupport 仅断言自身声明字段的策略不兼容，在此直接逐方法覆盖；
 * 2 个 Dto 的单参 copy（参数为父类实体类型）同样手动覆盖。
 */
class BeanCopyCoverageTest {

    @Test
    void shouldEnumerateAllBeanClasses() {
        CopyCoverageTestSupport.coverAll(List.of(
            // req
            FunCategoryCreateReq.class,
            FunCategoryInfoReq.class,
            FunCategoryListReq.class,
            FunCategoryUpdateReq.class,
            FunFunctionCreateReq.class,
            FunFunctionInfoReq.class,
            FunFunctionPageReq.class,
            FunFunctionTestReq.class,
            FunFunctionUpdateReq.class,
            // resp
            FunCategoryResp.class,
            FunCategoryTreeResp.class,
            FunFunctionPageResp.class,
            FunFunctionResp.class
        ));
    }

    @Test
    void funCategoryCopyShouldCoverAllBranches() {
        // 全量拷贝：target 为 null（方法内自动创建），断言业务字段与父类字段全部复制
        FunCategory source = filledCategory();
        FunCategory copied = FunCategory.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getPcode(), copied.getPcode());
        assertEquals(source.getCategoryCode(), copied.getCategoryCode());
        assertEquals(source.getCategoryName(), copied.getCategoryName());
        assertEquals(source.getDescription(), copied.getDescription());
        assertEquals(source.getVisible(), copied.getVisible());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateTime(), copied.getCreateTime());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateTime(), copied.getUpdateTime());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        // source 为 null：直接返回 target
        FunCategory target = new FunCategory();
        assertSame(target, FunCategory.copy(null, target));

        // 增量拷贝：source 全字段非 null，target 全字段被覆盖
        FunCategory incrementalTarget = new FunCategory();
        FunCategory.copyIfNotNull(filledCategory(), incrementalTarget);
        assertEquals(source.getCategoryName(), incrementalTarget.getCategoryName());
        assertEquals(source.getRemark(), incrementalTarget.getRemark());
        assertEquals(source.getVersion(), incrementalTarget.getVersion());

        // 增量拷贝：source 全字段为 null 时目标保持原值
        FunCategory keepTarget = filledCategory();
        FunCategory afterCopy = FunCategory.copyIfNotNull(new FunCategory(), keepTarget);
        assertSame(keepTarget, afterCopy);
        assertEquals("C1", afterCopy.getCategoryCode());

        // 增量拷贝：target 为 null 时方法内自动创建
        FunCategory autoTarget = FunCategory.copyIfNotNull(filledCategory(), null);
        assertNotNull(autoTarget);
        assertEquals("C1", autoTarget.getCategoryCode());
    }

    @Test
    void funFunctionCopyShouldCoverAllBranches() {
        FunFunction source = filledFunction();
        FunFunction copied = FunFunction.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getCategoryCode(), copied.getCategoryCode());
        assertEquals(source.getFunCode(), copied.getFunCode());
        assertEquals(source.getFunName(), copied.getFunName());
        assertEquals(source.getFunParams(), copied.getFunParams());
        assertEquals(source.getFunLanguage(), copied.getFunLanguage());
        assertEquals(source.getFunBody(), copied.getFunBody());
        assertEquals(source.getFunReturn(), copied.getFunReturn());
        assertEquals(source.getFunDesc(), copied.getFunDesc());
        assertEquals(source.getFunMockData(), copied.getFunMockData());
        assertEquals(source.getVisible(), copied.getVisible());
        assertEquals(source.getDefaultFlag(), copied.getDefaultFlag());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateTime(), copied.getCreateTime());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateTime(), copied.getUpdateTime());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        FunFunction target = new FunFunction();
        assertSame(target, FunFunction.copy(null, target));

        FunFunction incrementalTarget = new FunFunction();
        FunFunction.copyIfNotNull(filledFunction(), incrementalTarget);
        assertEquals(source.getFunBody(), incrementalTarget.getFunBody());
        assertEquals(source.getFunMockData(), incrementalTarget.getFunMockData());
        assertEquals(source.getDefaultFlag(), incrementalTarget.getDefaultFlag());

        FunFunction keepTarget = filledFunction();
        FunFunction afterCopy = FunFunction.copyIfNotNull(new FunFunction(), keepTarget);
        assertSame(keepTarget, afterCopy);
        assertEquals("f1", afterCopy.getFunCode());

        FunFunction autoTarget = FunFunction.copyIfNotNull(filledFunction(), null);
        assertNotNull(autoTarget);
        assertEquals("f1", autoTarget.getFunCode());
    }

    @Test
    void funCategoryDtoCopyShouldMapEntity() {
        FunCategory source = filledCategory();
        FunCategoryDto dto = FunCategoryDto.copy(source);
        assertEquals(source.getId(), dto.getId());
        assertEquals(source.getCategoryCode(), dto.getCategoryCode());
        assertEquals(source.getCategoryName(), dto.getCategoryName());
        assertNull(dto.getChildren());
    }

    @Test
    void funFunctionDtoCopyShouldMapEntity() {
        FunFunction source = filledFunction();
        FunFunctionDto dto = FunFunctionDto.copy(source);
        assertEquals(source.getId(), dto.getId());
        assertEquals(source.getFunCode(), dto.getFunCode());
        assertEquals(source.getFunName(), dto.getFunName());
        assertNull(dto.getParam());
    }

    // ---------- 全字段测试数据 ----------

    private FunCategory filledCategory() {
        FunCategory entity = new FunCategory();
        entity.setId(1L);
        entity.setPcode("0");
        entity.setCategoryCode("C1");
        entity.setCategoryName("分类1");
        entity.setDescription("描述");
        entity.setVisible(1);
        entity.setSort(2);
        entity.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        entity.setCreateBy("admin");
        entity.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        entity.setUpdateBy("ops");
        entity.setRemark("备注");
        entity.setVersion(3);
        return entity;
    }

    private FunFunction filledFunction() {
        FunFunction entity = new FunFunction();
        entity.setId(2L);
        entity.setCategoryCode("C1");
        entity.setFunCode("f1");
        entity.setFunName("函数1");
        entity.setFunParams("param");
        entity.setFunLanguage("JavaScript");
        entity.setFunBody("return param;");
        entity.setFunReturn("String");
        entity.setFunDesc("说明");
        entity.setFunMockData("mock");
        entity.setVisible(1);
        entity.setDefaultFlag(0);
        entity.setSort(2);
        entity.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        entity.setCreateBy("admin");
        entity.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        entity.setUpdateBy("ops");
        entity.setRemark("备注");
        entity.setVersion(3);
        return entity;
    }
}
