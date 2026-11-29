package com.wkclz.micro.mask.bean;

import com.wkclz.micro.mask.bean.dto.MdmMaskRuleDto;
import com.wkclz.micro.mask.bean.entity.MdmMaskRule;
import com.wkclz.micro.mask.bean.req.MaskRuleCreateReq;
import com.wkclz.micro.mask.bean.req.MaskRuleInfoReq;
import com.wkclz.micro.mask.bean.req.MaskRulePageReq;
import com.wkclz.micro.mask.bean.req.MaskRuleTestReq;
import com.wkclz.micro.mask.bean.req.MaskRuleUpdateReq;
import com.wkclz.micro.mask.bean.resp.MaskRulePageResp;
import com.wkclz.micro.mask.bean.resp.MaskRuleResp;
import com.wkclz.micro.mask.bean.resp.MaskRuleTestResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * bean 包全量覆盖测试：
 * Req/Resp/Dto 通过 CopyCoverageTestSupport.coverAll 安全遍历（无匹配手写拷贝方法时为空遍历）；
 * MdmMaskRule 的手写 copy/copyIfNotNull 由工具逐字段断言，null 分支在此专项补充；
 * MdmMaskRuleDto.copy(source) 为单参 Entity 转 Dto 拷贝，工具按类型不匹配自动跳过，在此直接覆盖。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/req/resp）
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                MdmMaskRule.class,
                // dto
                MdmMaskRuleDto.class,
                // req
                MaskRuleCreateReq.class,
                MaskRuleInfoReq.class,
                MaskRulePageReq.class,
                MaskRuleTestReq.class,
                MaskRuleUpdateReq.class,
                // resp
                MaskRulePageResp.class,
                MaskRuleResp.class,
                MaskRuleTestResp.class
        );
    }

    @Test
    void shouldEnumerateAllBeanClasses() {
        CopyCoverageTestSupport.coverAll(allBeanClasses());
    }

    @Test
    void maskRuleCopyShouldCoverNullBranches() {
        // source 为 null：target 为 null 时方法内自动创建并直接返回
        assertNotNull(MdmMaskRule.copy(null, null));
        assertNotNull(MdmMaskRule.copyIfNotNull(null, null));

        // target 为 null、source 有值：返回新建对象并完成全量拷贝
        MdmMaskRule source = filledRule();
        MdmMaskRule copied = MdmMaskRule.copy(source, null);
        assertEquals(source.getMaskRuleCode(), copied.getMaskRuleCode());
        assertEquals(source.getMaskRuleName(), copied.getMaskRuleName());
        assertEquals(source.getEnableFlag(), copied.getEnableFlag());
        assertEquals(source.getMockValue(), copied.getMockValue());
    }

    @Test
    void maskRuleDtoCopyShouldConvertEntity() {
        MdmMaskRule source = filledRule();
        MdmMaskRuleDto dto = MdmMaskRuleDto.copy(source);
        assertEquals(source.getMaskRuleCode(), dto.getMaskRuleCode());
        assertEquals(source.getMockValue(), dto.getMockValue());
        assertNull(dto.getMaskValue());
        assertNull(dto.getMaskType());
    }

    /**
     * 全字段测试数据
     */
    private MdmMaskRule filledRule() {
        MdmMaskRule rule = new MdmMaskRule();
        rule.setId(1L);
        rule.setMaskRuleCode("R001");
        rule.setMaskRuleName("手机号脱敏");
        rule.setRequestMethod("GET");
        rule.setRequestUri("/**");
        rule.setMaskJsonPath("$.mobile");
        rule.setMaskRuleRegular("\\d{4}");
        rule.setMaskRuleScript("function mask(s){return s;}");
        rule.setEnableFlag(1);
        rule.setMockValue("13812340000");
        rule.setSort(1);
        rule.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        rule.setCreateBy("admin");
        rule.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        rule.setUpdateBy("ops");
        rule.setRemark("remark");
        rule.setVersion(3);
        return rule;
    }

}
