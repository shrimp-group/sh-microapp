package com.wkclz.micro.validate.validator;

import com.wkclz.micro.validate.bean.enums.ValidatorTypeEnum;
import com.wkclz.micro.validate.validator.impl.RequiredValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * 验证器工厂测试：全部 25 种类型均有注册验证器，注册可覆盖并可恢复
 */
class ValidatorFactoryTest {

    @Test
    void everyValidatorTypeShouldHaveRegisteredValidator() {
        for (ValidatorTypeEnum type : ValidatorTypeEnum.values()) {
            assertNotNull(ValidatorFactory.getValidator(type), type.name() + " should have validator");
        }
    }

    @Test
    void registerValidatorShouldOverrideAndRestore() {
        IValidator custom = new RequiredValidator();
        ValidatorFactory.registerValidator(ValidatorTypeEnum.EMAIL, custom);
        assertSame(custom, ValidatorFactory.getValidator(ValidatorTypeEnum.EMAIL));

        // 恢复原有注册，避免影响其他用例
        ValidatorFactory.registerValidator(ValidatorTypeEnum.EMAIL, new com.wkclz.micro.validate.validator.impl.EmailValidator());
        assertEquals(com.wkclz.micro.validate.validator.impl.EmailValidator.class,
                ValidatorFactory.getValidator(ValidatorTypeEnum.EMAIL).getClass());
    }

    @Test
    void validatorOfSameTypeShouldBeSingletonInstance() {
        assertSame(ValidatorFactory.getValidator(ValidatorTypeEnum.REQUIRED),
                ValidatorFactory.getValidator(ValidatorTypeEnum.REQUIRED));
        assertNull(ValidatorFactory.getValidator(null));
    }

    @Test
    void factoryShouldBeInstantiable() {
        // 纯静态工具类，实例化仅覆盖默认构造器
        assertNotNull(new ValidatorFactory());
    }

}
