package com.wkclz.micro.pay.schedule;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.pay.bean.entity.PayOrder;
import com.wkclz.micro.pay.config.PayConfig;
import com.wkclz.micro.pay.mapper.PayOrderMapper;
import com.wkclz.micro.pay.spi.PayOrderSpi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 支付超时取消定时任务单元测试
 */
@ExtendWith(MockitoExtension.class)
class WxPayTimeoutScheduleTest {

    @Mock
    private PayConfig payConfig;
    @Mock
    private PayOrderSpi payOrderSpi;
    @Mock
    private PayOrderMapper payOrderMapper;

    @InjectMocks
    private WxPayTimeoutSchedule schedule;

    private void removeSpi() {
        ReflectionTestUtils.setField(schedule, "payOrderSpi", null);
    }

    private PayOrder timeoutOrder(String payStatus, int minusMinutes) {
        PayOrder order = new PayOrder();
        order.setId(1L);
        order.setOrderNo("O001");
        order.setPayStatus(payStatus);
        order.setCreateTime(LocalDateTime.now().minusMinutes(minusMinutes));
        return order;
    }

    @Test
    void shouldSkipWhenDisabled() {
        when(payConfig.getPayTimeoutCancelEnable()).thenReturn(0);
        schedule.wxOrderPayStatusSync();
        verify(payOrderMapper, never()).getTimeoutPayingOrders(any());
    }

    @Test
    void shouldSkipWhenEnableNull() {
        when(payConfig.getPayTimeoutCancelEnable()).thenReturn(null);
        schedule.wxOrderPayStatusSync();
    }

    @Test
    void shouldRejectWhenSpiMissing() {
        when(payConfig.getPayTimeoutCancelEnable()).thenReturn(1);
        removeSpi();
        org.junit.jupiter.api.Assertions.assertThrows(ValidationException.class, () -> schedule.wxOrderPayStatusSync());
    }

    @Test
    void shouldSkipWhenNoTimeoutOrders() {
        when(payConfig.getPayTimeoutCancelEnable()).thenReturn(1);
        when(payConfig.getPayTimeoutCancelMinute()).thenReturn(20);
        when(payOrderMapper.getTimeoutPayingOrders(any())).thenReturn(List.of());
        schedule.wxOrderPayStatusSync();
    }

    @Test
    void shouldSkipWhenStatusNotTimeoutCandidate() {
        when(payConfig.getPayTimeoutCancelEnable()).thenReturn(1);
        when(payConfig.getPayTimeoutCancelMinute()).thenReturn(20);
        when(payOrderMapper.getTimeoutPayingOrders(any())).thenReturn(List.of(timeoutOrder("PAID", 120)));
        schedule.wxOrderPayStatusSync();
        verify(payOrderMapper, never()).updateByIdSelective(any());
    }

    @Test
    void shouldSkipWhenOrderNotYetTimeout() {
        when(payConfig.getPayTimeoutCancelEnable()).thenReturn(1);
        when(payConfig.getPayTimeoutCancelMinute()).thenReturn(60);
        when(payOrderMapper.getTimeoutPayingOrders(any())).thenReturn(List.of(timeoutOrder("PAYING", 10)));
        schedule.wxOrderPayStatusSync();
        verify(payOrderMapper, never()).updateByIdSelective(any());
    }

    @Test
    void shouldCancelTimeoutOrder() {
        when(payConfig.getPayTimeoutCancelEnable()).thenReturn(1);
        when(payConfig.getPayTimeoutCancelMinute()).thenReturn(20);
        PayOrder order = timeoutOrder("PAYING", 60);
        when(payOrderMapper.getTimeoutPayingOrders(any())).thenReturn(List.of(order));

        schedule.wxOrderPayStatusSync();

        verify(payOrderMapper).updateByIdSelective(order);
        verify(payOrderSpi).updateOrderToTimeout("O001");
    }

    @Test
    void shouldContinueWhenSpiUpdateFailed() {
        when(payConfig.getPayTimeoutCancelEnable()).thenReturn(1);
        when(payConfig.getPayTimeoutCancelMinute()).thenReturn(20);
        PayOrder order = timeoutOrder("NEW", 60);
        when(payOrderMapper.getTimeoutPayingOrders(any())).thenReturn(List.of(order));
        doThrow(new RuntimeException("spi down")).when(payOrderSpi).updateOrderToTimeout(any());

        schedule.wxOrderPayStatusSync();

        verify(payOrderMapper).updateByIdSelective(order);
    }

}
