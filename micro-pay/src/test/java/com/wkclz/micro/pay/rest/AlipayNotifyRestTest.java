package com.wkclz.micro.pay.rest;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.pay.bean.entity.PayOrder;
import com.wkclz.micro.pay.helper.AlipayHelper;
import com.wkclz.micro.pay.rest.notify.AlipayNotifyRest;
import com.wkclz.micro.pay.service.PayOrderService;
import com.wkclz.micro.pay.spi.PayOrderSpi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 支付宝回调 REST 单元测试（Helper/SPI 全部 mock）
 */
@ExtendWith(MockitoExtension.class)
class AlipayNotifyRestTest {

    @Mock
    private PayOrderSpi payOrderSpi;
    @Mock
    private AlipayHelper alipayHelper;
    @Mock
    private PayOrderService payOrderService;

    @InjectMocks
    private AlipayNotifyRest rest;

    private MockHttpServletRequest alipayRequest(String outTradeNo) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("out_trade_no", outTradeNo);
        request.setParameter("trade_status", "TRADE_SUCCESS");
        request.setParameter("trade_no", "trade-1");
        return request;
    }

    @Test
    void shouldRejectWhenSpiMissing() {
        ReflectionTestUtils.setField(rest, "payOrderSpi", null);
        assertThrows(ValidationException.class,
            () -> rest.alipayNotify(alipayRequest("O001"), new MockHttpServletResponse(), "T001", "app-1"));
    }

    @Test
    void shouldReturnWhenSignVerifyFailed() {
        when(alipayHelper.signVerifie(any(), any(), eq("T001"))).thenReturn(false);

        rest.alipayNotify(alipayRequest("O001"), new MockHttpServletResponse(), "T001", "app-1");

        verify(payOrderService, never()).getPayOrderByOutTradeNo(any());
    }

    @Test
    void shouldReturnWhenOutTradeNoBlank() {
        when(alipayHelper.signVerifie(any(), any(), eq("T001"))).thenReturn(true);

        rest.alipayNotify(alipayRequest(""), new MockHttpServletResponse(), "T001", "app-1");

        verify(payOrderService, never()).getPayOrderByOutTradeNo(any());
    }

    @Test
    void shouldReturnWhenOrderNotExist() {
        when(alipayHelper.signVerifie(any(), any(), eq("T001"))).thenReturn(true);
        when(payOrderService.getPayOrderByOutTradeNo("O001")).thenReturn(null);

        rest.alipayNotify(alipayRequest("O001"), new MockHttpServletResponse(), "T001", "app-1");

        verify(alipayHelper, never()).payNotify(any(), any(), any(), any());
    }

    @Test
    void shouldReturnWhenPayNotifyIgnored() {
        PayOrder order = new PayOrder();
        order.setOrderNo("O001");
        order.setOutTradeNo("O001");
        when(alipayHelper.signVerifie(any(), any(), eq("T001"))).thenReturn(true);
        when(payOrderService.getPayOrderByOutTradeNo("O001")).thenReturn(order);
        when(alipayHelper.payNotify(any(), any(), any(), any())).thenReturn(null);

        rest.alipayNotify(alipayRequest("O001"), new MockHttpServletResponse(), "T001", "app-1");

        verify(payOrderService, never()).update(any());
        Mockito.verify(payOrderSpi, never()).updateOrderToPaid(any());
    }

    @Test
    void shouldUpdateOrderAndNotifyPaidWhenSuccess() {
        PayOrder order = new PayOrder();
        order.setOrderNo("O001");
        order.setOutTradeNo("O001");
        order.setPayMethod("ALI_PAY");
        order.setPayFlowNo("trade-1");
        order.setPayTime(java.time.LocalDateTime.of(2026, 1, 1, 12, 0));
        when(alipayHelper.signVerifie(any(), any(), eq("T001"))).thenReturn(true);
        when(payOrderService.getPayOrderByOutTradeNo("O001")).thenReturn(order);
        when(alipayHelper.payNotify(any(), any(), any(), any())).thenReturn(order);

        rest.alipayNotify(alipayRequest("O001"), new MockHttpServletResponse(), "T001", "app-1");

        verify(payOrderService).update(order);
        verify(payOrderSpi).updateOrderToPaid(any());
    }

    @Test
    void shouldContinueWhenSpiUpdateFailed() {
        PayOrder order = new PayOrder();
        order.setOrderNo("O001");
        order.setOutTradeNo("O001");
        when(alipayHelper.signVerifie(any(), any(), eq("T001"))).thenReturn(true);
        when(payOrderService.getPayOrderByOutTradeNo("O001")).thenReturn(order);
        when(alipayHelper.payNotify(any(), any(), any(), any())).thenReturn(order);
        Mockito.doThrow(new RuntimeException("spi down")).when(payOrderSpi).updateOrderToPaid(any());

        rest.alipayNotify(alipayRequest("O001"), new MockHttpServletResponse(), "T001", "app-1");

        verify(payOrderService).update(order);
    }

}
