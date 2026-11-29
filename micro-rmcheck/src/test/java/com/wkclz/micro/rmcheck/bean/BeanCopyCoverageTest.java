package com.wkclz.micro.rmcheck.bean;

import com.wkclz.micro.rmcheck.bean.dto.RmCheckRuleDto;
import com.wkclz.micro.rmcheck.bean.dto.RmCheckRuleItemDto;
import com.wkclz.micro.rmcheck.bean.entity.RmCheckRule;
import com.wkclz.micro.rmcheck.bean.entity.RmCheckRuleItem;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleCreateReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleInfoReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleItemCreateReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleItemInfoReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleItemListReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleItemUpdateReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRulePageReq;
import com.wkclz.micro.rmcheck.bean.req.RmCheckRuleUpdateReq;
import com.wkclz.micro.rmcheck.bean.resp.RmCheckRuleItemResp;
import com.wkclz.micro.rmcheck.bean.resp.RmCheckRulePageResp;
import com.wkclz.micro.rmcheck.bean.resp.RmCheckRuleResp;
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
 * Req/Resp/Dto 通过 CopyCoverageTestSupport.coverAll 安全遍历（无匹配手写拷贝方法时为空遍历）；
 * 两个实体的手写 copy/copyIfNotNull 因需覆盖 BaseEntity 父类字段的拷贝行，
 * 在此直接逐方法覆盖（与 micro-msg 的 BeanCopyCoverageTest 同一策略）；
 * 两个 Dto 的 copy(source) 为单参 Entity 转 Dto 拷贝，工具按类型不匹配自动跳过，在此直接覆盖。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp）
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                RmCheckRule.class,
                RmCheckRuleItem.class,
                // dto
                RmCheckRuleDto.class,
                RmCheckRuleItemDto.class,
                // req
                RmCheckRuleCreateReq.class,
                RmCheckRuleInfoReq.class,
                RmCheckRuleItemCreateReq.class,
                RmCheckRuleItemInfoReq.class,
                RmCheckRuleItemListReq.class,
                RmCheckRuleItemUpdateReq.class,
                RmCheckRulePageReq.class,
                RmCheckRuleUpdateReq.class,
                // resp
                RmCheckRuleItemResp.class,
                RmCheckRulePageResp.class,
                RmCheckRuleResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        // 非实体类（无匹配手写 copy 方法）安全遍历；实体类的拷贝断言见下方专项用例
        CopyCoverageTestSupport.coverAll(allBeanClasses().stream()
                .filter(type -> !RmCheckRule.class.equals(type))
                .filter(type -> !RmCheckRuleItem.class.equals(type))
                .toList());
    }

    @Test
    void ruleCopyShouldCoverAllLines() {
        RmCheckRule source = filledRule();
        RmCheckRule copied = RmCheckRule.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getRuleCode(), copied.getRuleCode());
        assertEquals(source.getTableName(), copied.getTableName());
        assertEquals(source.getColumnName(), copied.getColumnName());
        assertEquals(source.getEnableFlag(), copied.getEnableFlag());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateTime(), copied.getCreateTime());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateTime(), copied.getUpdateTime());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        RmCheckRule target = new RmCheckRule();
        assertSame(target, RmCheckRule.copy(null, target));

        RmCheckRule incrementalTarget = new RmCheckRule();
        RmCheckRule.copyIfNotNull(filledRule(), incrementalTarget);
        assertEquals("R001", incrementalTarget.getRuleCode());
        assertEquals("rm_user", incrementalTarget.getTableName());
        assertEquals("user_name", incrementalTarget.getColumnName());
        assertEquals(1, incrementalTarget.getEnableFlag());
        assertEquals("admin", incrementalTarget.getCreateBy());
        assertEquals("ops", incrementalTarget.getUpdateBy());
        assertEquals(3, incrementalTarget.getVersion());

        RmCheckRule keepTarget = filledRule();
        RmCheckRule.copyIfNotNull(new RmCheckRule(), keepTarget);
        assertEquals("R001", keepTarget.getRuleCode());
        assertEquals("rm_user", keepTarget.getTableName());
        assertEquals("user_name", keepTarget.getColumnName());
    }

    @Test
    void itemCopyShouldCoverAllLines() {
        RmCheckRuleItem source = filledItem();
        RmCheckRuleItem copied = RmCheckRuleItem.copy(source, null);
        assertEquals(source.getId(), copied.getId());
        assertEquals(source.getRuleCode(), copied.getRuleCode());
        assertEquals(source.getCheckTableName(), copied.getCheckTableName());
        assertEquals(source.getCheckColumnName(), copied.getCheckColumnName());
        assertEquals(source.getNoticeMessage(), copied.getNoticeMessage());
        assertEquals(source.getEnableFlag(), copied.getEnableFlag());
        assertEquals(source.getSort(), copied.getSort());
        assertEquals(source.getCreateTime(), copied.getCreateTime());
        assertEquals(source.getCreateBy(), copied.getCreateBy());
        assertEquals(source.getUpdateTime(), copied.getUpdateTime());
        assertEquals(source.getUpdateBy(), copied.getUpdateBy());
        assertEquals(source.getRemark(), copied.getRemark());
        assertEquals(source.getVersion(), copied.getVersion());

        RmCheckRuleItem target = new RmCheckRuleItem();
        assertSame(target, RmCheckRuleItem.copy(null, target));

        RmCheckRuleItem incrementalTarget = new RmCheckRuleItem();
        RmCheckRuleItem.copyIfNotNull(filledItem(), incrementalTarget);
        assertEquals("R001", incrementalTarget.getRuleCode());
        assertEquals("rm_dict_item", incrementalTarget.getCheckTableName());
        assertEquals("dict_code", incrementalTarget.getCheckColumnName());
        assertEquals("提示", incrementalTarget.getNoticeMessage());
        assertEquals("admin", incrementalTarget.getCreateBy());
        assertEquals(3, incrementalTarget.getVersion());

        RmCheckRuleItem keepTarget = filledItem();
        RmCheckRuleItem.copyIfNotNull(new RmCheckRuleItem(), keepTarget);
        assertEquals("R001", keepTarget.getRuleCode());
        assertEquals("rm_dict_item", keepTarget.getCheckTableName());
        assertEquals("dict_code", keepTarget.getCheckColumnName());
        assertEquals("提示", keepTarget.getNoticeMessage());
    }

    @Test
    void ruleDtoCopyShouldConvertEntity() {
        RmCheckRule source = filledRule();
        RmCheckRuleDto dto = RmCheckRuleDto.copy(source);
        assertEquals(source.getRuleCode(), dto.getRuleCode());
        assertEquals(source.getTableName(), dto.getTableName());
        assertEquals(source.getColumnName(), dto.getColumnName());
        assertNull(dto.getTableSchema());
        assertNull(dto.getItemCount());

        // source 为 null：方法内自动创建空 Dto 直接返回
        assertNotNull(RmCheckRuleDto.copy(null));
    }

    @Test
    void itemDtoCopyShouldConvertEntity() {
        RmCheckRuleItem source = filledItem();
        RmCheckRuleItemDto dto = RmCheckRuleItemDto.copy(source);
        assertEquals(source.getRuleCode(), dto.getRuleCode());
        assertEquals(source.getCheckTableName(), dto.getCheckTableName());
        assertEquals(source.getCheckColumnName(), dto.getCheckColumnName());
        assertNull(dto.getTableSchema());
        assertNull(dto.getCheckValue());

        // source 为 null：方法内自动创建空 Dto 直接返回
        assertNotNull(RmCheckRuleItemDto.copy(null));
    }

    // ---------- 全字段测试数据 ----------

    private RmCheckRule filledRule() {
        RmCheckRule entity = new RmCheckRule();
        entity.setId(1L);
        entity.setRuleCode("R001");
        entity.setTableName("rm_user");
        entity.setColumnName("user_name");
        entity.setEnableFlag(1);
        entity.setSort(1);
        entity.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        entity.setCreateBy("admin");
        entity.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        entity.setUpdateBy("ops");
        entity.setRemark("remark");
        entity.setVersion(3);
        return entity;
    }

    private RmCheckRuleItem filledItem() {
        RmCheckRuleItem entity = new RmCheckRuleItem();
        entity.setId(2L);
        entity.setRuleCode("R001");
        entity.setCheckTableName("rm_dict_item");
        entity.setCheckColumnName("dict_code");
        entity.setNoticeMessage("提示");
        entity.setEnableFlag(1);
        entity.setSort(1);
        entity.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        entity.setCreateBy("admin");
        entity.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        entity.setUpdateBy("ops");
        entity.setRemark("remark");
        entity.setVersion(3);
        return entity;
    }

}
