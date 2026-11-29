package com.wkclz.micro.points;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 积分模块常量覆盖测试
 */
class PointsConstantsTest {

    @Test
    void constantsShouldBeExposed() {
        assertEquals(0, PointsConstants.POINTS_TO_CASH_RATE.compareTo(BigDecimal.ONE));
        assertEquals("2099-12-31 23:59:59", PointsConstants.DEFAULT_EXPIRE_TIME);
        assertEquals("points:idempotent:", PointsConstants.IDEMPOTENT_KEY_PREFIX);
        assertEquals("points:lock:", PointsConstants.LOCK_KEY_PREFIX);
    }

    @Test
    void privateConstructorShouldBeInvokable() throws Exception {
        Constructor<PointsConstants> constructor = PointsConstants.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertNotNull(constructor.newInstance());
    }

}
