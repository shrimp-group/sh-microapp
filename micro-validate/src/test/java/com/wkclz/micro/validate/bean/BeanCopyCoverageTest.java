package com.wkclz.micro.validate.bean;

import com.wkclz.micro.validate.bean.dto.ValidateRuleDto;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldDto;
import com.wkclz.micro.validate.bean.dto.ValidateRuleFieldValidatorDto;
import com.wkclz.micro.validate.bean.dto.ValidateRuleValidatorTemplateDto;
import com.wkclz.micro.validate.bean.entity.ValidateRule;
import com.wkclz.micro.validate.bean.entity.ValidateRuleField;
import com.wkclz.micro.validate.bean.entity.ValidateRuleFieldValidator;
import com.wkclz.micro.validate.bean.entity.ValidateRuleValidatorTemplate;
import com.wkclz.micro.validate.bean.enums.ValidatorTypeEnum;
import com.wkclz.micro.validate.bean.req.CommonRuleReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleCreateReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleInfoReq;
import com.wkclz.micro.validate.bean.req.ValidateRulePageReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleUpdateReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorCreateReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorInfoReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorPageReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorUpdateReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorTemplateCreateReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorTemplateInfoReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorTemplatePageReq;
import com.wkclz.micro.validate.bean.req.ValidateRuleValidatorTemplateUpdateReq;
import com.wkclz.micro.validate.bean.resp.CommonRuleResp;
import com.wkclz.micro.validate.bean.resp.ValidateRuleResp;
import com.wkclz.micro.validate.bean.resp.ValidateRuleValidatorResp;
import com.wkclz.micro.validate.bean.resp.ValidateRuleValidatorTemplateResp;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * bean 包全量覆盖测试：
 * 实体手写 copy/copyIfNotNull 由 CopyCoverageTestSupport.coverAll 断言字段一致性；
 * null 入参分支与 Dto 的 entity→Dto 单参 copy（签名不匹配 support 自动发现）在此补充覆盖
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类（entity/dto/enums/req/resp，含嵌套类），供 coverAll 空遍历与拷贝断言使用
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
                // entity
                ValidateRule.class,
                ValidateRuleField.class,
                ValidateRuleFieldValidator.class,
                ValidateRuleValidatorTemplate.class,
                // dto
                ValidateRuleDto.class,
                ValidateRuleFieldDto.class,
                ValidateRuleFieldValidatorDto.class,
                ValidateRuleValidatorTemplateDto.class,
                // enums
                ValidatorTypeEnum.class,
                // req
                CommonRuleReq.class,
                ValidateRuleCreateReq.class,
                ValidateRuleInfoReq.class,
                ValidateRulePageReq.class,
                ValidateRuleUpdateReq.class,
                ValidateRuleValidatorCreateReq.class,
                ValidateRuleValidatorInfoReq.class,
                ValidateRuleValidatorPageReq.class,
                ValidateRuleValidatorUpdateReq.class,
                ValidateRuleValidatorTemplateCreateReq.class,
                ValidateRuleValidatorTemplateInfoReq.class,
                ValidateRuleValidatorTemplatePageReq.class,
                ValidateRuleValidatorTemplateUpdateReq.class,
                // resp
                CommonRuleResp.class,
                ValidateRuleResp.class,
                ValidateRuleValidatorResp.class,
                ValidateRuleValidatorTemplateResp.class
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
    void entityCopyNullBranchesShouldBeCovered() throws Exception {
        List<Class<?>> entities = List.of(
                ValidateRule.class,
                ValidateRuleField.class,
                ValidateRuleFieldValidator.class,
                ValidateRuleValidatorTemplate.class
        );
        for (Class<?> type : entities) {
            Method copy = type.getMethod("copy", type, type);
            Method copyIfNotNull = type.getMethod("copyIfNotNull", type, type);
            Object empty = type.getDeclaredConstructor().newInstance();

            // target 为 null：方法内自动创建
            Object created = copy.invoke(null, empty, null);
            assertNotNull(created, type.getSimpleName() + ".copy should create target when null");
            // source 为 null：直接返回 target
            Object sameTarget = copy.invoke(null, null, empty);
            assertSame(empty, sameTarget, type.getSimpleName() + ".copy should return target when source null");

            // copyIfNotNull 的两个 null 分支
            Object ifNotNullCreated = copyIfNotNull.invoke(null, empty, null);
            assertNotNull(ifNotNullCreated, type.getSimpleName() + ".copyIfNotNull should create target when null");
            Object ifNotNullSame = copyIfNotNull.invoke(null, null, empty);
            assertSame(empty, ifNotNullSame, type.getSimpleName() + ".copyIfNotNull should return target when source null");
        }
    }

    @Test
    void dtoCopyShouldConvertFromEntity() {
        assertNotNull(ValidateRuleDto.copy(new ValidateRule()));
        assertNotNull(ValidateRuleFieldDto.copy(new ValidateRuleField()));
        assertNotNull(ValidateRuleFieldValidatorDto.copy(new ValidateRuleFieldValidator()));
        assertNotNull(ValidateRuleValidatorTemplateDto.copy(new ValidateRuleValidatorTemplate()));
    }

    @Test
    void entityCopyShouldCarryBusinessFields() {
        ValidateRule source = new ValidateRule();
        source.setFormRuleCode("R001");
        source.setFormRuleName("校验规则一");

        ValidateRule target = ValidateRule.copy(source, new ValidateRule());
        assertEquals("R001", target.getFormRuleCode());
        assertEquals("校验规则一", target.getFormRuleName());

        ValidateRuleDto dto = ValidateRuleDto.copy(source);
        assertEquals("R001", dto.getFormRuleCode());
        assertEquals("校验规则一", dto.getFormRuleName());
    }

}
