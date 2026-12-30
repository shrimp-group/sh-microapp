package com.wkclz.micro.validate.bean.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * 表单验证器类型枚举测试
 */
class ValidatorTypeEnumTest {

    @Test
    void shouldContainAllValidatorTypes() {
        ValidatorTypeEnum[] values = ValidatorTypeEnum.values();
        assertEquals(25, values.length);
        assertEquals(ValidatorTypeEnum.REQUIRED, ValidatorTypeEnum.valueOf("REQUIRED"));
    }

    @Test
    void descShouldNotBlankForAllTypes() {
        for (ValidatorTypeEnum type : ValidatorTypeEnum.values()) {
            assertFalse(type.getDesc() == null || type.getDesc().isBlank(),
                    type.name() + " desc should not be blank");
        }
    }

}
