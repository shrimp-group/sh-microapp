package com.wkclz.micro.points.helper;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.redis.helper.RedisHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 积分幂等助手单元测试（mock RedisHelper）
 * 覆盖：参数校验、结果缓存命中/未命中、处理中标记抢占、结果缓存与标记清理
 */
@ExtendWith(MockitoExtension.class)
class PointsIdempotentHelperTest {

    @Mock
    private RedisHelper redisHelper;

    @InjectMocks
    private PointsIdempotentHelper helper;

    @Test
    void tryIdempotentShouldRejectNullBizType() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> helper.tryIdempotent(null, "SN1"));
        assertEquals("幂等业务类型不能为空", ex.getMessage());
    }

    @Test
    void tryIdempotentShouldRejectBlankBizNo() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> helper.tryIdempotent(PointsIdempotentHelper.IdempotentBizType.ISSUE, " "));
        assertEquals("幂等业务单据号不能为空", ex.getMessage());
    }

    @Test
    void tryIdempotentShouldMissWhenNoCache() {
        when(redisHelper.getString("points:idempotent:ISSUE:SN1")).thenReturn(null);

        PointsIdempotentHelper.IdempotentResult result =
                helper.tryIdempotent(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN1");

        assertFalse(result.isHit());
        assertNull(result.getCachedResult());
    }

    @Test
    void tryIdempotentShouldHitWhenCached() {
        when(redisHelper.getString("points:idempotent:ISSUE:SN1")).thenReturn("{\"flowNo\":\"PI1\"}");

        PointsIdempotentHelper.IdempotentResult result =
                helper.tryIdempotent(PointsIdempotentHelper.IdempotentBizType.ISSUE, "SN1");

        assertTrue(result.isHit());
        assertEquals("{\"flowNo\":\"PI1\"}", result.getCachedResult());
    }

    @Test
    void markProcessingShouldRejectNullBizType() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> helper.markProcessing(null, "SN1"));
        assertEquals("幂等业务类型不能为空", ex.getMessage());
    }

    @Test
    void markProcessingShouldRejectBlankBizNo() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> helper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CONSUME, null));
        assertEquals("幂等业务单据号不能为空", ex.getMessage());
    }

    @Test
    void markProcessingShouldAcquireWhenAbsent() {
        when(redisHelper.setIfAbsent(eq("points:idempotent:proc:CONSUME:O1"), anyString(),
                eq(30L), eq(TimeUnit.SECONDS))).thenReturn(true);

        boolean acquired = helper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CONSUME, "O1");

        assertTrue(acquired);
    }

    @Test
    void markProcessingShouldFailWhenOccupied() {
        when(redisHelper.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class))).thenReturn(false);

        boolean acquired = helper.markProcessing(PointsIdempotentHelper.IdempotentBizType.CONSUME, "O1");

        assertFalse(acquired);
    }

    @Test
    void cacheResultShouldRejectBlankBizNo() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> helper.cacheResult(PointsIdempotentHelper.IdempotentBizType.REFUND, " ", "{}"));
        assertEquals("幂等业务单据号不能为空", ex.getMessage());
    }

    @Test
    void cacheResultShouldWriteCacheAndClearProcessingMark() {
        helper.cacheResult(PointsIdempotentHelper.IdempotentBizType.REFUND, "O1", "{}");

        verify(redisHelper).setString(eq("points:idempotent:REFUND:O1"), eq("{}"),
                eq(24L), eq(TimeUnit.HOURS));
        verify(redisHelper).delete("points:idempotent:proc:REFUND:O1");
    }

    @Test
    void cacheResultShouldRejectNullBizType() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> helper.cacheResult(null, "O1", "{}"));
        assertEquals("幂等业务类型不能为空", ex.getMessage());
    }

}
