package com.wkclz.micro.pay.schedule;

import com.github.binarywang.wxpay.bean.request.WxPayOrderQueryV3Request;
import com.github.binarywang.wxpay.bean.result.WxPayOrderQueryV3Result;
import com.github.binarywang.wxpay.exception.WxPayException;
import com.github.binarywang.wxpay.service.WxPayService;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.pay.bean.entity.PayOrder;
import com.wkclz.micro.pay.cache.WxpayClientCache;
import com.wkclz.micro.pay.config.PayConfig;
import com.wkclz.micro.pay.mapper.PayOrderMapper;
import com.wkclz.micro.pay.spi.PayOrderSpi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 微信支付状态同步定时任务单元测试
 */
@ExtendWith(MockitoExtension.class)
class WxpayOrderScheduleTest {

    @Mock
    private PayConfig payConfig;
    @Mock
    private PayOrderSpi payOrderSpi;
    @Mock
    private PayOrderMapper payOrderMapper;
    @Mock
    private WxpayClientCache wxpayClientCache;
    @Mock
    private WxPayService wxPayService;

    @InjectMocks
    private WxpayOrderSchedule schedule;

    private void removeSpi() {
        ReflectionTestUtils.setField(schedule, "payOrderSpi", null);
    }

    private PayOrder payingOrder() {
        PayOrder order = new PayOrder();
        order.setOrderNo("O001");
        order.setOutTradeNo("O001");
        order.setTenantCode("T001");
        order.setMchId("mch");
        order.setPayStatus("PAYING");
        order.setPayMethod("WX_PAY");
        order.setPaymentAmount(new BigDecimal("100"));
        return order;
    }

    private WxPayOrderQueryV3Result queryResult(String tradeState, int totalFee) {
        WxPayOrderQueryV3Result result = new WxPayOrderQueryV3Result();
        result.setTradeState(tradeState);
        result.setTransactionId("flow-1");
        result.setTradeType("JSAPI");
        result.setBankType("CMB");
        result.setSuccessTime("2026-01-01T12:00:00+08:00");
        WxPayOrderQueryV3Result.Amount amount = new WxPayOrderQueryV3Result.Amount();
        amount.setTotal(totalFee);
        result.setAmount(amount);
        return result;
    }

    @Test
    void shouldSkipWhenDisabled() {
        when(payConfig.getPayStatusSyncEnable()).thenReturn(0);
        schedule.wxOrderPayStatusSync();
        verify(payOrderMapper, org.mockito.Mockito.never()).getPayingOrders();
    }

    @Test
    void shouldSkipWhenEnableNull() {
        when(payConfig.getPayStatusSyncEnable()).thenReturn(null);
        schedule.wxOrderPayStatusSync();
    }

    @Test
    void shouldRejectWhenSpiMissing() {
        when(payConfig.getPayStatusSyncEnable()).thenReturn(1);
        removeSpi();
        assertThrows(ValidationException.class, () -> schedule.wxOrderPayStatusSync());
    }

    @Test
    void shouldSkipWhenNoPayingOrders() {
        when(payConfig.getPayStatusSyncEnable()).thenReturn(1);
        when(payOrderMapper.getPayingOrders()).thenReturn(List.of());
        schedule.wxOrderPayStatusSync();
    }

    @Test
    void shouldContinueWhenTradeNotSuccess() throws Exception {
        when(payConfig.getPayStatusSyncEnable()).thenReturn(1);
        when(payOrderMapper.getPayingOrders()).thenReturn(List.of(payingOrder()));
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.queryOrderV3(any(WxPayOrderQueryV3Request.class))).thenReturn(queryResult("NOTPAY", 10000));

        schedule.wxOrderPayStatusSync();

        verify(payOrderMapper, org.mockito.Mockito.never()).updateByIdSelective(any());
    }

    @Test
    void shouldRejectWhenAmountMismatch() throws Exception {
        when(payConfig.getPayStatusSyncEnable()).thenReturn(1);
        when(payOrderMapper.getPayingOrders()).thenReturn(List.of(payingOrder()));
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.queryOrderV3(any(WxPayOrderQueryV3Request.class))).thenReturn(queryResult("SUCCESS", 99999));

        assertThrows(ValidationException.class, () -> schedule.wxOrderPayStatusSync());
    }

    @Test
    void shouldMarkPaidAndNotifySpiWhenTradeSuccess() throws Exception {
        when(payConfig.getPayStatusSyncEnable()).thenReturn(1);
        PayOrder order = payingOrder();
        when(payOrderMapper.getPayingOrders()).thenReturn(List.of(order));
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.queryOrderV3(any(WxPayOrderQueryV3Request.class))).thenReturn(queryResult("SUCCESS", 10000));

        schedule.wxOrderPayStatusSync();

        verify(payOrderMapper).updateByIdSelective(order);
        verify(payOrderSpi).updateOrderToPaid(any());
        assertEquals("PAID", order.getPayStatus());
    }

    @Test
    void shouldContinueWhenSpiUpdateFailed() throws Exception {
        when(payConfig.getPayStatusSyncEnable()).thenReturn(1);
        PayOrder order = payingOrder();
        when(payOrderMapper.getPayingOrders()).thenReturn(List.of(order));
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.queryOrderV3(any(WxPayOrderQueryV3Request.class))).thenReturn(queryResult("SUCCESS", 10000));
        doThrow(new RuntimeException("spi down")).when(payOrderSpi).updateOrderToPaid(any());

        schedule.wxOrderPayStatusSync();

        verify(payOrderMapper).updateByIdSelective(order);
    }

    @Test
    void shouldRethrowWhenQueryFailed() throws Exception {
        when(payConfig.getPayStatusSyncEnable()).thenReturn(1);
        when(payOrderMapper.getPayingOrders()).thenReturn(List.of(payingOrder()));
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.queryOrderV3(any(WxPayOrderQueryV3Request.class))).thenThrow(new WxPayException("query down"));

        assertThrows(RuntimeException.class, () -> schedule.wxOrderPayStatusSync());
    }

}
