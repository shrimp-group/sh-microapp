package com.wkclz.micro.points.bean.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 积分枚举取值覆盖测试
 */
class PointsEnumTest {

    @Test
    void consumeStatusShouldExposeValue() {
        assertEquals("冻结", PointsConsumeStatus.FROZEN.getValue());
        assertEquals("已扣减", PointsConsumeStatus.DEDUCTED.getValue());
        assertEquals("已取消", PointsConsumeStatus.CANCELLED.getValue());
        for (PointsConsumeStatus status : PointsConsumeStatus.values()) {
            assertNotNull(status.getValue());
        }
    }

    @Test
    void deductionStatusShouldExposeValue() {
        assertEquals("待处理", PointsDeductionStatus.PENDING.getValue());
        assertEquals("已处理", PointsDeductionStatus.PROCESSED.getValue());
        assertEquals("已完成", PointsDeductionStatus.COMPLETED.getValue());
        assertEquals("部分完成", PointsDeductionStatus.PARTIAL.getValue());
        assertEquals("已取消", PointsDeductionStatus.CANCELLED.getValue());
        for (PointsDeductionStatus status : PointsDeductionStatus.values()) {
            assertNotNull(status.getValue());
        }
    }

    @Test
    void sourceTypeShouldExposeValue() {
        assertEquals("发放", PointsSourceType.ISSUANCE.getValue());
        assertEquals("回退", PointsSourceType.REFUND.getValue());
        assertEquals("管理员手动发放", PointsSourceType.ADMIN_ISSUE.getValue());
        for (PointsSourceType type : PointsSourceType.values()) {
            assertNotNull(type.getValue());
        }
    }

}
