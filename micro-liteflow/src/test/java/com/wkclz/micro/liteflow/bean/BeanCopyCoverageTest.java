package com.wkclz.micro.liteflow.bean;

import com.wkclz.micro.liteflow.bean.dto.LiteflowChainDto;
import com.wkclz.micro.liteflow.bean.dto.LiteflowScriptDto;
import com.wkclz.micro.liteflow.bean.entity.LiteflowChain;
import com.wkclz.micro.liteflow.bean.entity.LiteflowScript;
import com.wkclz.micro.liteflow.bean.req.LiteflowChainCreateReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowChainInfoReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowChainPageReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowChainUpdateReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowScriptCreateReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowScriptInfoReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowScriptPageReq;
import com.wkclz.micro.liteflow.bean.req.LiteflowScriptUpdateReq;
import com.wkclz.micro.liteflow.bean.resp.LiteflowChainPageResp;
import com.wkclz.micro.liteflow.bean.resp.LiteflowChainResp;
import com.wkclz.micro.liteflow.bean.resp.LiteflowScriptPageResp;
import com.wkclz.micro.liteflow.bean.resp.LiteflowScriptResp;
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
 * Dto/Req/Resp 通过 CopyCoverageTestSupport.coverAll 枚举（无手写拷贝方法时为安全空遍历）；
 * 2 个实体的手写 copy/copyIfNotNull 因需覆盖 BaseEntity 父类字段的拷贝行，
 * 在此直接逐方法覆盖（与 micro-points/micro-msg 的 BeanCopyCoverageTest 同一策略）；
 * 2 个 Dto 的单参 copy(source) 入参为实体类型，coverAll 无法匹配，单独断言。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp），供 coverAll 空遍历与实例化检查使用
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                LiteflowChain.class,
                LiteflowScript.class,
                // dto
                LiteflowChainDto.class,
                LiteflowScriptDto.class,
                // req
                LiteflowChainCreateReq.class,
                LiteflowChainInfoReq.class,
                LiteflowChainPageReq.class,
                LiteflowChainUpdateReq.class,
                LiteflowScriptCreateReq.class,
                LiteflowScriptInfoReq.class,
                LiteflowScriptPageReq.class,
                LiteflowScriptUpdateReq.class,
                // resp
                LiteflowChainPageResp.class,
                LiteflowChainResp.class,
                LiteflowScriptPageResp.class,
                LiteflowScriptResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        // 非实体类（无手写 copy 方法）安全遍历；实体类的拷贝断言见下方专项用例
        CopyCoverageTestSupport.coverAll(allBeanClasses().stream()
                .filter(type -> !LiteflowChain.class.equals(type))
                .filter(type -> !LiteflowScript.class.equals(type))
                .toList());
    }

    @Test
    void shouldInstantiateAllBeanClasses() throws Exception {
        for (Class<?> type : allBeanClasses()) {
            var ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }

    @Test
    void chainCopyShouldCoverAllLines() {
        LiteflowChain source = filledChain();
        LiteflowChain copied = LiteflowChain.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getChainName(), copied.getChainName());
        assertEquals(source.getChainDesc(), copied.getChainDesc());
        assertEquals(source.getElData(), copied.getElData());
        assertEquals(source.getRoute(), copied.getRoute());
        assertEquals(source.getNamespace(), copied.getNamespace());
        assertEquals(source.getEnable(), copied.getEnable());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        LiteflowChain target = new LiteflowChain();
        assertSame(target, LiteflowChain.copy(null, target));

        LiteflowChain incrementalTarget = new LiteflowChain();
        LiteflowChain.copyIfNotNull(filledChain(), incrementalTarget);
        assertEquals(source.getChainName(), incrementalTarget.getChainName());
        assertEquals(source.getElData(), incrementalTarget.getElData());
        assertEquals(source.getNamespace(), incrementalTarget.getNamespace());
        assertEquals(source.getCreateTime(), incrementalTarget.getCreateTime());

        LiteflowChain keepTarget = filledChain();
        LiteflowChain.copyIfNotNull(new LiteflowChain(), keepTarget);
        assertEquals("C1", keepTarget.getChainName());
    }

    @Test
    void scriptCopyShouldCoverAllLines() {
        LiteflowScript source = filledScript();
        LiteflowScript copied = LiteflowScript.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getScriptId(), copied.getScriptId());
        assertEquals(source.getScriptName(), copied.getScriptName());
        assertEquals(source.getScriptData(), copied.getScriptData());
        assertEquals(source.getScriptType(), copied.getScriptType());
        assertEquals(source.getScriptLanguage(), copied.getScriptLanguage());
        assertEquals(source.getEnable(), copied.getEnable());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        LiteflowScript target = new LiteflowScript();
        assertSame(target, LiteflowScript.copy(null, target));

        LiteflowScript incrementalTarget = new LiteflowScript();
        LiteflowScript.copyIfNotNull(filledScript(), incrementalTarget);
        assertEquals(source.getScriptId(), incrementalTarget.getScriptId());
        assertEquals(source.getScriptData(), incrementalTarget.getScriptData());
        assertEquals(source.getScriptLanguage(), incrementalTarget.getScriptLanguage());
        assertEquals(source.getUpdateTime(), incrementalTarget.getUpdateTime());

        LiteflowScript keepTarget = filledScript();
        LiteflowScript.copyIfNotNull(new LiteflowScript(), keepTarget);
        assertEquals("S1", keepTarget.getScriptId());
    }

    @Test
    void chainDtoCopyShouldCoverAllLines() {
        LiteflowChain source = filledChain();
        LiteflowChainDto dto = LiteflowChainDto.copy(source);
        assertEquals(source.getId(), dto.getId());
        assertEquals(source.getChainName(), dto.getChainName());
        assertEquals(source.getElData(), dto.getElData());
        assertEquals(source.getNamespace(), dto.getNamespace());
        assertNull(LiteflowChainDto.copy(null).getChainName());
    }

    @Test
    void scriptDtoCopyShouldCoverAllLines() {
        LiteflowScript source = filledScript();
        LiteflowScriptDto dto = LiteflowScriptDto.copy(source);
        assertEquals(source.getId(), dto.getId());
        assertEquals(source.getScriptId(), dto.getScriptId());
        assertEquals(source.getScriptType(), dto.getScriptType());
        assertEquals(source.getScriptLanguage(), dto.getScriptLanguage());
        assertNull(LiteflowScriptDto.copy(null).getScriptId());
    }

    // ---------- 全字段测试数据 ----------

    private LiteflowChain filledChain() {
        LiteflowChain entity = new LiteflowChain();
        entity.setId(1L);
        entity.setChainName("C1");
        entity.setChainDesc("desc");
        entity.setElData("THEN(a, b)");
        entity.setRoute("/chain");
        entity.setNamespace("ns");
        entity.setEnable(1);
        fillBaseFields(entity);
        return entity;
    }

    private LiteflowScript filledScript() {
        LiteflowScript entity = new LiteflowScript();
        entity.setId(2L);
        entity.setScriptId("S1");
        entity.setScriptName("script");
        entity.setScriptData("return true;");
        entity.setScriptType("logic");
        entity.setScriptLanguage("groovy");
        entity.setEnable(1);
        fillBaseFields(entity);
        return entity;
    }

    private void fillBaseFields(LiteflowChain entity) {
        entity.setSort(1);
        entity.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        entity.setCreateBy("admin");
        entity.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        entity.setUpdateBy("ops");
        entity.setRemark("remark");
        entity.setVersion(3);
    }

    private void fillBaseFields(LiteflowScript entity) {
        entity.setSort(1);
        entity.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        entity.setCreateBy("admin");
        entity.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        entity.setUpdateBy("ops");
        entity.setRemark("remark");
        entity.setVersion(3);
    }

}
