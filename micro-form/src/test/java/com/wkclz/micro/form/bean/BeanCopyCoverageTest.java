package com.wkclz.micro.form.bean;

import com.wkclz.micro.form.bean.dto.MdmFormItemDto;
import com.wkclz.micro.form.bean.dto.MdmFormDto;
import com.wkclz.micro.form.bean.dto.MdmFormRuleDto;
import com.wkclz.micro.form.bean.dto.MdmFormRuleFieldDto;
import com.wkclz.micro.form.bean.dto.MdmFormRuleFieldValidatorDto;
import com.wkclz.micro.form.bean.dto.MdmFormRuleValidatorTemplateDto;
import com.wkclz.micro.form.bean.entity.MdmForm;
import com.wkclz.micro.form.bean.entity.MdmFormItem;
import com.wkclz.micro.form.bean.entity.MdmFormRule;
import com.wkclz.micro.form.bean.entity.MdmFormRuleField;
import com.wkclz.micro.form.bean.entity.MdmFormRuleFieldValidator;
import com.wkclz.micro.form.bean.entity.MdmFormRuleValidatorTemplate;
import com.wkclz.micro.form.bean.enums.ValidatorTypeEnum;
import com.wkclz.micro.form.bean.req.CommonFormInfoReq;
import com.wkclz.micro.form.bean.req.CommonFormListReq;
import com.wkclz.micro.form.bean.req.CommonFormRuleReq;
import com.wkclz.micro.form.bean.req.MdmFormCreateReq;
import com.wkclz.micro.form.bean.req.MdmFormInfoReq;
import com.wkclz.micro.form.bean.req.MdmFormPageReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleCreateReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleInfoReq;
import com.wkclz.micro.form.bean.req.MdmFormRulePageReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleUpdateReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorCreateReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorInfoReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorPageReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorTemplateCreateReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorTemplateInfoReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorTemplatePageReq;
import com.wkclz.micro.form.bean.req.MdmFormRuleValidatorTemplateUpdateReq;
import com.wkclz.micro.form.bean.req.MdmFormUpdateReq;
import com.wkclz.micro.form.bean.resp.CommonFormResp;
import com.wkclz.micro.form.bean.resp.CommonFormRuleResp;
import com.wkclz.micro.form.bean.resp.MdmFormPageResp;
import com.wkclz.micro.form.bean.resp.MdmFormResp;
import com.wkclz.micro.form.bean.resp.MdmFormRuleResp;
import com.wkclz.micro.form.bean.resp.MdmFormRuleValidatorResp;
import com.wkclz.micro.form.bean.resp.MdmFormRuleValidatorTemplateResp;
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
                MdmForm.class,
                MdmFormItem.class,
                MdmFormRule.class,
                MdmFormRuleField.class,
                MdmFormRuleFieldValidator.class,
                MdmFormRuleValidatorTemplate.class,
                // dto
                MdmFormDto.class,
                MdmFormItemDto.class,
                MdmFormRuleDto.class,
                MdmFormRuleFieldDto.class,
                MdmFormRuleFieldValidatorDto.class,
                MdmFormRuleValidatorTemplateDto.class,
                // enums
                ValidatorTypeEnum.class,
                // req
                CommonFormInfoReq.class,
                CommonFormListReq.class,
                CommonFormRuleReq.class,
                MdmFormCreateReq.class,
                MdmFormCreateReq.MdmFormItemReq.class,
                MdmFormInfoReq.class,
                MdmFormPageReq.class,
                MdmFormRuleCreateReq.class,
                MdmFormRuleInfoReq.class,
                MdmFormRulePageReq.class,
                MdmFormRuleUpdateReq.class,
                MdmFormRuleValidatorCreateReq.class,
                MdmFormRuleValidatorInfoReq.class,
                MdmFormRuleValidatorPageReq.class,
                MdmFormRuleValidatorTemplateCreateReq.class,
                MdmFormRuleValidatorTemplateInfoReq.class,
                MdmFormRuleValidatorTemplatePageReq.class,
                MdmFormRuleValidatorTemplateUpdateReq.class,
                MdmFormUpdateReq.class,
                MdmFormUpdateReq.MdmFormItemReq.class,
                // resp
                CommonFormResp.class,
                CommonFormRuleResp.class,
                MdmFormPageResp.class,
                MdmFormResp.class,
                MdmFormResp.MdmFormItemResp.class,
                MdmFormRuleResp.class,
                MdmFormRuleValidatorResp.class,
                MdmFormRuleValidatorTemplateResp.class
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
                MdmForm.class,
                MdmFormItem.class,
                MdmFormRule.class,
                MdmFormRuleField.class,
                MdmFormRuleFieldValidator.class,
                MdmFormRuleValidatorTemplate.class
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
        assertNotNull(MdmFormDto.copy(new MdmForm()));
        assertNotNull(MdmFormItemDto.copy(new MdmFormItem()));
        assertNotNull(MdmFormRuleDto.copy(new MdmFormRule()));
        assertNotNull(MdmFormRuleFieldDto.copy(new MdmFormRuleField()));
        assertNotNull(MdmFormRuleFieldValidatorDto.copy(new MdmFormRuleFieldValidator()));
        assertNotNull(MdmFormRuleValidatorTemplateDto.copy(new MdmFormRuleValidatorTemplate()));
    }

    @Test
    void entityCopyShouldCarryBusinessFields() {
        MdmForm source = new MdmForm();
        source.setFormCode("F001");
        source.setFormName("表单一");

        MdmForm target = MdmForm.copy(source, new MdmForm());
        assertEquals("F001", target.getFormCode());
        assertEquals("表单一", target.getFormName());

        MdmFormDto dto = MdmFormDto.copy(source);
        assertEquals("F001", dto.getFormCode());
        assertEquals("表单一", dto.getFormName());
    }

}
