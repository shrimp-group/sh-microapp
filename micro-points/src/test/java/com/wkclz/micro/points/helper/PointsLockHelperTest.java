package com.wkclz.micro.points.helper;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.redis.helper.RedisLock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 积分用户锁助手单元测试（mock RedisLock）
 * 覆盖：参数校验、获取锁成功/失败、业务异常仍释放锁、Runnable 重载
 */
@ExtendWith(MockitoExtension.class)
class PointsLockHelperTest {

    @Mock
    private RedisLock redisLock;

    @InjectMocks
    private PointsLockHelper helper;

    @Test
    void executeWithUserLockShouldRejectBlankUserCode() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> helper.executeWithUserLock(" ", () -> "OK"));
        assertEquals("用户编码不能为空", ex.getMessage());
    }

    @Test
    void executeWithUserLockShouldExecuteAndRelease() {
        when(redisLock.tryLockWithRetry(eq("points:lock:U001"), eq(30L), eq(TimeUnit.SECONDS),
                anyInt(), anyLong(), any(TimeUnit.class))).thenReturn("req-1");

        String result = helper.executeWithUserLock("U001", () -> "OK");

        assertEquals("OK", result);
        verify(redisLock).releaseLock("points:lock:U001", "req-1");
    }

    @Test
    void executeWithUserLockShouldFailWhenLockOccupied() {
        when(redisLock.tryLockWithRetry(anyString(), anyLong(), any(TimeUnit.class),
                anyInt(), anyLong(), any(TimeUnit.class))).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> helper.executeWithUserLock("U001", () -> "OK"));

        assertEquals("用户积分操作处理中，请稍后重试", ex.getMessage());
        verify(redisLock, never()).releaseLock(anyString(), anyString());
    }

    @Test
    void executeWithUserLockShouldReleaseWhenSupplierThrows() {
        when(redisLock.tryLockWithRetry(anyString(), anyLong(), any(TimeUnit.class),
                anyInt(), anyLong(), any(TimeUnit.class))).thenReturn("req-1");

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> helper.executeWithUserLock("U001", () -> {
                    throw new IllegalStateException("biz fail");
                }));

        assertEquals("biz fail", ex.getMessage());
        verify(redisLock).releaseLock("points:lock:U001", "req-1");
    }

    @Test
    void executeWithUserLockShouldSupportRunnable() {
        when(redisLock.tryLockWithRetry(anyString(), anyLong(), any(TimeUnit.class),
                anyInt(), anyLong(), any(TimeUnit.class))).thenReturn("req-1");

        helper.executeWithUserLock("U001", () -> {
            // Runnable 分支：无返回值业务逻辑
        });

        verify(redisLock).releaseLock("points:lock:U001", "req-1");
    }

    @Test
    void executeWithUserLockRunnableShouldReturnNullResult() {
        when(redisLock.tryLockWithRetry(anyString(), anyLong(), any(TimeUnit.class),
                anyInt(), anyLong(), any(TimeUnit.class))).thenReturn("req-1");

        Object result = helper.executeWithUserLock("U001", (Supplier<Void>) () -> null);

        assertNull(result);
    }

}
