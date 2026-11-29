package com.wkclz.micro.points.job;

import com.wkclz.micro.points.config.PointConfig;
import com.wkclz.micro.points.job.impl.PointsExpireImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * 积分过期定时任务入口单元测试
 * 覆盖：XxlJob/Spring Schedule 两个 handler 的开关分支（enabled!=1 跳过，enabled==1 执行）
 */
@ExtendWith(MockitoExtension.class)
class PointsExpireJobTest {

    @Mock
    private PointsExpireImpl pointsExpireImpl;

    private PointConfig config(int enabled) {
        PointConfig config = new PointConfig();
        config.setPointsExpireEnabled(enabled);
        return config;
    }

    @Test
    void xxlJobHandlerShouldSkipWhenDisabled() {
        PointsExpireJob.XxlJobHandler handler = new PointsExpireJob.XxlJobHandler();
        ReflectionTestUtils.setField(handler, "pointConfig", config(0));
        ReflectionTestUtils.setField(handler, "pointsExpireImpl", pointsExpireImpl);

        handler.execute();

        verify(pointsExpireImpl, never()).doExecute();
    }

    @Test
    void xxlJobHandlerShouldExecuteWhenEnabled() {
        PointsExpireJob.XxlJobHandler handler = new PointsExpireJob.XxlJobHandler();
        ReflectionTestUtils.setField(handler, "pointConfig", config(1));
        ReflectionTestUtils.setField(handler, "pointsExpireImpl", pointsExpireImpl);

        handler.execute();

        verify(pointsExpireImpl).doExecute();
    }

    @Test
    void scheduleHandlerShouldSkipWhenDisabled() {
        PointsExpireJob.ScheduleHandler handler = new PointsExpireJob.ScheduleHandler();
        ReflectionTestUtils.setField(handler, "pointConfig", config(0));
        ReflectionTestUtils.setField(handler, "pointsExpireImpl", pointsExpireImpl);

        handler.execute();

        verify(pointsExpireImpl, never()).doExecute();
    }

    @Test
    void scheduleHandlerShouldExecuteWhenEnabled() {
        PointsExpireJob.ScheduleHandler handler = new PointsExpireJob.ScheduleHandler();
        ReflectionTestUtils.setField(handler, "pointConfig", config(1));
        ReflectionTestUtils.setField(handler, "pointsExpireImpl", pointsExpireImpl);

        handler.execute();

        verify(pointsExpireImpl).doExecute();
    }

    @Test
    void outerClassShouldBeInstantiable() {
        // 外层宿主类默认构造器覆盖
        assertNotNull(new PointsExpireJob());
    }

}
