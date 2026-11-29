package com.wkclz.micro.pay.service;

import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.points.service.PointsConsumeService;
import com.wkclz.micro.points.service.PointsRefundService;
import com.wkclz.micro.pay.bean.dto.OrderInfoForPay;
import com.wkclz.micro.pay.bean.dto.PayOrderDto;
import com.wkclz.micro.pay.bean.entity.PayOrder;
import com.wkclz.micro.pay.bean.req.PayOrderMockPayReq;
import com.wkclz.micro.pay.bean.req.PayOrderReq;
import com.wkclz.micro.pay.config.PayConfig;
import com.wkclz.micro.pay.helper.AlipayHelper;
import com.wkclz.micro.pay.helper.WxpayHelper;
import com.wkclz.micro.pay.spi.PayOrderSpi;
import com.wkclz.redis.helper.RedisIdGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户端支付编排服务单元测试（纯 Mockito，不依赖 Spring 上下文，静态上下文全部 mock）
 */
@ExtendWith(MockitoExtension.class)
class ShopOrderServiceTest {

    @Mock
    private PayConfig payConfig;
    @Mock
    private PayOrderSpi payOrderSpi;
    @Mock
    private WxpayHelper wxpayHelper;
    @Mock
    private AlipayHelper alipayHelper;
    @Mock
    private PayOrderService payOrderService;
    @Mock
    private RedisIdGenerator redisIdGenerator;
    @Mock
    private PointsConsumeService consumeService;
    @Mock
    private PointsRefundService pointsRefundService;

    @InjectMocks
    private ShopOrderService shopOrderService;

    private void removeSpi() {
        ReflectionTestUtils.setField(shopOrderService, "payOrderSpi", null);
    }

    private OrderInfoForPay orderInfo(String status) {
        OrderInfoForPay info = new OrderInfoForPay();
        info.setOrderNo("O001");
        info.setUserCode("U001");
        info.setTenantCode("T001");
        info.setTotalAmount(new BigDecimal("100"));
        info.setDiscountAmount(BigDecimal.ZERO);
        info.setPaymentAmount(new BigDecimal("100"));
        info.setPoints(BigDecimal.ZERO);
        info.setOrderDesc("desc");
        info.setOrderStatus(status);
        return info;
    }

    private PayOrderMockPayReq mockReq() {
        PayOrderMockPayReq req = new PayOrderMockPayReq();
        req.setOrderNo("O001");
        req.setPayMethod("MOCK_PAY");
        return req;
    }

    private PayOrderReq payReq(String payMethod, String terminalType) {
        PayOrderReq req = new PayOrderReq();
        req.setOrderNo("O001");
        req.setPayMethod(payMethod);
        req.setTerminalType(terminalType);
        return req;
    }

    private PayOrder payOrder(String payMethod, String terminalType) {
        PayOrder order = new PayOrder();
        order.setOrderNo("O001");
        order.setUserCode("U001");
        order.setTenantCode("T001");
        order.setTotalAmount(new BigDecimal("100"));
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setPaymentAmount(new BigDecimal("100"));
        order.setPayMethod(payMethod);
        order.setTerminalType(terminalType);
        return order;
    }

    private PayOrder lastOrder(String payStatus, String payMethod, String outTradeNo) {
        PayOrder order = new PayOrder();
        order.setId(1L);
        order.setOrderNo("O001");
        order.setOutTradeNo(outTradeNo);
        order.setPayStatus(payStatus);
        order.setPayMethod(payMethod);
        order.setVersion(1);
        return order;
    }

    /**
     * mock 登录上下文（tenantCode/userCode），供 paramCheck 使用
     */
    private MockedStatic<IdentityContext> identity(String tenantCode, String userCode) {
        MockedStatic<IdentityContext> mocked = Mockito.mockStatic(IdentityContext.class);
        mocked.when(IdentityContext::getTenantCode).thenReturn(tenantCode);
        mocked.when(IdentityContext::getUserCode).thenReturn(userCode);
        return mocked;
    }

    // ==================== mockPayWithOrderInfo ====================

    @Test
    void shouldRejectMockPayWhenSpiMissing() {
        removeSpi();
        ValidationException ex = assertThrows(ValidationException.class, () -> shopOrderService.mockPayWithOrderInfo(mockReq()));
        assertEquals("订单信息查询服务未配置，无法发起支付", ex.getMessage());
    }

    @Test
    void shouldRejectMockPayWhenOrderNoBlank() {
        PayOrderMockPayReq req = mockReq();
        req.setOrderNo(" ");
        assertThrows(ValidationException.class, () -> shopOrderService.mockPayWithOrderInfo(req));
    }

    @Test
    void shouldRejectMockPayWhenPayMethodBlank() {
        PayOrderMockPayReq req = mockReq();
        req.setPayMethod(null);
        assertThrows(ValidationException.class, () -> shopOrderService.mockPayWithOrderInfo(req));
    }

    @Test
    void shouldRejectMockPayWhenOrderNotExist() {
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(null);
        ValidationException ex = assertThrows(ValidationException.class, () -> shopOrderService.mockPayWithOrderInfo(mockReq()));
        assertEquals("订单号 O001 不存在", ex.getMessage());
    }

    @Test
    void shouldRejectMockPayWhenStatusNotPayable() {
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(orderInfo("PAID"));
        ValidationException ex = assertThrows(ValidationException.class, () -> shopOrderService.mockPayWithOrderInfo(mockReq()));
        assertEquals("订单无法发起支付: O001, 状态异常: PAID", ex.getMessage());
    }

    @Test
    void shouldRejectMockPayWhenDiscountOverTotal() {
        OrderInfoForPay info = orderInfo("NEW");
        info.setDiscountAmount(new BigDecimal("101"));
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(info);
        assertThrows(ValidationException.class, () -> shopOrderService.mockPayWithOrderInfo(mockReq()));
    }

    @Test
    void shouldRejectMockPayWhenPaymentNegative() {
        OrderInfoForPay info = orderInfo("NEW");
        info.setPaymentAmount(new BigDecimal("-1"));
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(info);
        assertThrows(ValidationException.class, () -> shopOrderService.mockPayWithOrderInfo(mockReq()));
    }

    @Test
    void shouldMockPaySuccessfullyWithPoints() {
        OrderInfoForPay info = orderInfo("NEW");
        info.setPoints(BigDecimal.ONE);
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(info);
        when(redisIdGenerator.generateIdWithPrefix("pay_flow_")).thenReturn("pay_flow_1");

        PayOrderDto result;
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            result = shopOrderService.mockPayWithOrderInfo(mockReq());
        }

        assertNotNull(result);
        assertEquals("PAID", result.getPayStatus());
        assertEquals("pay_flow_1", result.getPayFlowNo());
        verify(consumeService).consume(any());
        verify(payOrderService).update(result);
        verify(payOrderSpi).updateOrderToPaying("O001");
        verify(payOrderSpi).updateOrderToPaid(any());
    }

    @Test
    void shouldContinueMockPayWhenUpdatePayingFailed() {
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(orderInfo("NEW"));
        when(redisIdGenerator.generateIdWithPrefix(anyString())).thenReturn("pay_flow_2");
        doThrow(new RuntimeException("spi down")).when(payOrderSpi).updateOrderToPaying("O001");

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            PayOrderDto result = shopOrderService.mockPayWithOrderInfo(mockReq());
            assertEquals("PAID", result.getPayStatus());
        }
    }

    @Test
    void shouldContinueMockPayWhenUpdatePaidFailed() {
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(orderInfo("NEW"));
        when(redisIdGenerator.generateIdWithPrefix(anyString())).thenReturn("pay_flow_3");
        doThrow(new RuntimeException("spi down")).when(payOrderSpi).updateOrderToPaid(any());

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            PayOrderDto result = shopOrderService.mockPayWithOrderInfo(mockReq());
            assertEquals("PAID", result.getPayStatus());
        }
    }

    @Test
    void shouldReleasePointsWhenMockPayCallbackFailed() {
        OrderInfoForPay info = orderInfo("NEW");
        info.setPoints(BigDecimal.ONE);
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(info);
        when(redisIdGenerator.generateIdWithPrefix(anyString())).thenReturn("pay_flow_4");
        doThrow(new RuntimeException("db down")).when(payOrderService).update(any());

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            assertThrows(RuntimeException.class, () -> shopOrderService.mockPayWithOrderInfo(mockReq()));
        }
        verify(consumeService).consume(any());
        verify(consumeService).releaseConsume(anyString(), anyString());
    }

    @Test
    void shouldKeepOriginalErrorWhenReleasePointsFailed() {
        OrderInfoForPay info = orderInfo("NEW");
        info.setPoints(BigDecimal.ONE);
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(info);
        when(redisIdGenerator.generateIdWithPrefix(anyString())).thenReturn("pay_flow_5");
        doThrow(new RuntimeException("db down")).when(payOrderService).update(any());
        doThrow(new RuntimeException("points down")).when(consumeService).releaseConsume(anyString(), anyString());

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            assertThrows(RuntimeException.class, () -> shopOrderService.mockPayWithOrderInfo(mockReq()));
        }
    }

    // ==================== payWithOrderInfo ====================

    @Test
    void shouldRejectPayWhenSpiMissing() {
        removeSpi();
        assertThrows(ValidationException.class, () -> shopOrderService.payWithOrderInfo(payReq("WX_PAY", "WX"), null, null));
    }

    @Test
    void shouldRejectPayWhenOrderNoBlank() {
        PayOrderReq req = payReq("WX_PAY", "WX");
        req.setOrderNo(null);
        assertThrows(ValidationException.class, () -> shopOrderService.payWithOrderInfo(req, null, null));
    }

    @Test
    void shouldRejectPayWhenPayMethodBlank() {
        assertThrows(ValidationException.class, () -> shopOrderService.payWithOrderInfo(payReq(null, "WX"), null, null));
    }

    @Test
    void shouldRejectPayWhenTerminalTypeBlank() {
        assertThrows(ValidationException.class, () -> shopOrderService.payWithOrderInfo(payReq("WX_PAY", null), null, null));
    }

    @Test
    void shouldRejectPayWhenOrderNotExist() {
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(null);
        assertThrows(ValidationException.class, () -> shopOrderService.payWithOrderInfo(payReq("WX_PAY", "WX"), null, null));
    }

    @Test
    void shouldRejectPayWhenStatusNotPayable() {
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(orderInfo("CANCEL"));
        assertThrows(ValidationException.class, () -> shopOrderService.payWithOrderInfo(payReq("WX_PAY", "WX"), null, null));
    }

    @Test
    void shouldRejectPayWhenDiscountOverTotal() {
        OrderInfoForPay info = orderInfo("NEW");
        info.setDiscountAmount(new BigDecimal("200"));
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(info);
        assertThrows(ValidationException.class, () -> shopOrderService.payWithOrderInfo(payReq("WX_PAY", "WX"), null, null));
    }

    @Test
    void shouldRejectPayWhenPaymentNegative() {
        OrderInfoForPay info = orderInfo("NEW");
        info.setPaymentAmount(BigDecimal.valueOf(-5));
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(info);
        assertThrows(ValidationException.class, () -> shopOrderService.payWithOrderInfo(payReq("WX_PAY", "WX"), null, null));
    }

    @Test
    void shouldPayWithWxpaySuccessfully() {
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(orderInfo("NEW"));
        PayOrderDto dto = new PayOrderDto();
        dto.setOrderNo("O001");
        dto.setPayStatus("PAYING");
        when(wxpayHelper.pay(any(), any(), any())).thenReturn(dto);

        PayOrderDto result;
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            result = shopOrderService.payWithOrderInfo(payReq("WX_PAY", "WX"), null, null);
        }

        assertNotNull(result);
        assertEquals("PAYING", result.getPayStatus());
        verify(wxpayHelper).pay(any(), any(), any());
        verify(payOrderSpi).updateOrderToPaying("O001");
    }

    @Test
    void shouldPayWithAlipayAndToleratePayingUpdateFailure() {
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(orderInfo("NEW"));
        PayOrderDto dto = new PayOrderDto();
        dto.setOrderNo("O001");
        when(alipayHelper.pay(any(), any(), any())).thenReturn(dto);
        doThrow(new RuntimeException("spi down")).when(payOrderSpi).updateOrderToPaying("O001");

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            PayOrderDto result = shopOrderService.payWithOrderInfo(payReq("ALI_PAY", "PC"), null, null);
            assertNotNull(result);
        }
        verify(alipayHelper).pay(any(), any(), any());
    }

    @Test
    void shouldRejectPayWhenPayerNotOwner() {
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(orderInfo("NEW"));
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U002")) {
            ValidationException ex = assertThrows(ValidationException.class,
                () -> shopOrderService.payWithOrderInfo(payReq("WX_PAY", "WX"), null, null));
            assertEquals("下单人和付款人不一致!", ex.getMessage());
        }
    }

    @Test
    void shouldRejectPayWhenTerminalTypeInvalid() {
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(orderInfo("NEW"));
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            assertThrows(ValidationException.class,
                () -> shopOrderService.payWithOrderInfo(payReq("WX_PAY", "UNKNOWN"), null, null));
        }
    }

    @Test
    void shouldRejectPayWhenPayMethodInvalid() {
        when(payOrderSpi.getOrderInfoForPay("O001")).thenReturn(orderInfo("NEW"));
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            ValidationException ex = assertThrows(ValidationException.class,
                () -> shopOrderService.payWithOrderInfo(payReq("CASH", "WX"), null, null));
            assertEquals("不支持的支付方式!", ex.getMessage());
        }
    }

    // ==================== createPayOrder：老订单与补偿分支 ====================

    @Test
    void shouldRejectWhenMultiActiveOrders() {
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of(
            lastOrder("PAYING", "WX_PAY", "O001-1"), lastOrder("PAYING", "WX_PAY", "O001-2")));
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            ValidationException ex = assertThrows(ValidationException.class,
                () -> shopOrderService.createPayOrder(payOrder("WX_PAY", "WX"), null, null));
            assertEquals("您的订单历史支付信息异常，请联系客服!", ex.getMessage());
        }
    }

    @Test
    void shouldRejectWhenLastOrderNotPayable() {
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of(lastOrder("PAID", "WX_PAY", "O001")));
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            ValidationException ex = assertThrows(ValidationException.class,
                () -> shopOrderService.createPayOrder(payOrder("WX_PAY", "WX"), null, null));
            assertEquals("您的订单历史支付状态异常，请联系客服!", ex.getMessage());
        }
    }

    @Test
    void shouldReuseLastOrderWithSeqIncrement() {
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of(lastOrder("PAYING", "WX_PAY", "O001-2")));
        when(wxpayHelper.pay(any(), any(), any())).thenReturn(new PayOrderDto());

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            shopOrderService.createPayOrder(payOrder("WX_PAY", "WX"), null, null);
        }
        // 同支付方式保留历史单信息，model.id=1 → update 分支
        verify(payOrderService).update(any());
        Mockito.verify(payOrderService, Mockito.never()).insert(any());
    }

    @Test
    void shouldKeepPayingOrderWithoutDashOutTradeNo() {
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of(lastOrder("PAYING", "WX_PAY", "O001")));
        when(wxpayHelper.pay(any(), any(), any())).thenReturn(new PayOrderDto());

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            shopOrderService.createPayOrder(payOrder("WX_PAY", "WX"), null, null);
        }
        verify(payOrderService).update(any());
    }

    @Test
    void shouldCancelWxOrderWhenSwitchPayMethod() {
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of(lastOrder("PAYING", "WX_PAY", "O001-1")));
        when(wxpayHelper.payClose(any())).thenReturn(R.ok());
        when(alipayHelper.pay(any(), any(), any())).thenReturn(new PayOrderDto());

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            shopOrderService.createPayOrder(payOrder("ALI_PAY", "PC"), null, null);
        }
        verify(wxpayHelper).payClose(any());
        verify(payOrderService).updateById(any());
        verify(payOrderService).insert(any());
        verify(alipayHelper).pay(any(), any(), any());
    }

    @Test
    void shouldContinueWhenWxOrderCloseFailed() {
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of(lastOrder("PAYING", "WX_PAY", "O001-1")));
        when(wxpayHelper.payClose(any())).thenReturn(R.error("close fail"));
        when(alipayHelper.pay(any(), any(), any())).thenReturn(new PayOrderDto());

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            shopOrderService.createPayOrder(payOrder("ALI_PAY", "PC"), null, null);
        }
        verify(wxpayHelper).payClose(any());
        verify(alipayHelper).pay(any(), any(), any());
    }

    @Test
    void shouldCancelAlipayOrderWhenSwitchPayMethod() {
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of(lastOrder("PAYING", "ALI_PAY", "O001-1")));
        when(alipayHelper.payClose(any())).thenReturn(R.ok());
        when(wxpayHelper.pay(any(), any(), any())).thenReturn(new PayOrderDto());

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            shopOrderService.createPayOrder(payOrder("WX_PAY", "WX"), null, null);
        }
        verify(alipayHelper).payClose(any());
        verify(payOrderService).updateById(any());
        verify(wxpayHelper).pay(any(), any(), any());
    }

    @Test
    void shouldContinueWhenAlipayOrderCloseFailed() {
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of(lastOrder("PAYING", "ALI_PAY", "O001-1")));
        when(alipayHelper.payClose(any())).thenReturn(R.error("close fail"));
        when(wxpayHelper.pay(any(), any(), any())).thenReturn(new PayOrderDto());

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            shopOrderService.createPayOrder(payOrder("WX_PAY", "WX"), null, null);
        }
        verify(wxpayHelper).pay(any(), any(), any());
    }

    @Test
    void shouldReleasePointsWhenWxpayFailed() {
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of());
        PayOrder order = payOrder("WX_PAY", "WX");
        order.setPoints(BigDecimal.ONE);
        when(wxpayHelper.pay(any(), any(), any())).thenThrow(new RuntimeException("wx down"));

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            assertThrows(RuntimeException.class, () -> shopOrderService.createPayOrder(order, null, null));
        }
        verify(consumeService).consume(any());
        verify(consumeService).releaseConsume(anyString(), eq("支付失败"));
    }

    @Test
    void shouldKeepOriginalErrorWhenReleasePointsFailedOnPay() {
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of());
        PayOrder order = payOrder("WX_PAY", "WX");
        order.setPoints(BigDecimal.ONE);
        when(wxpayHelper.pay(any(), any(), any())).thenThrow(new RuntimeException("wx down"));
        doThrow(new RuntimeException("points down")).when(consumeService).releaseConsume(anyString(), anyString());

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            assertThrows(RuntimeException.class, () -> shopOrderService.createPayOrder(order, null, null));
        }
    }

    @Test
    void shouldRejectUnsupportedPayMethod() {
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of());
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            ValidationException ex = assertThrows(ValidationException.class,
                () -> shopOrderService.createPayOrder(payOrder("UNION_PAY", "PC"), null, null));
            assertEquals("暂未支持的支付方式及途径", ex.getMessage());
        }
    }

    @Test
    void shouldRejectMockPayInProdEnv() {
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001");
             MockedStatic<com.wkclz.spring.config.Sys> sys = Mockito.mockStatic(com.wkclz.spring.config.Sys.class)) {
            sys.when(com.wkclz.spring.config.Sys::getCurrentEnv).thenReturn(com.wkclz.core.enums.EnvType.PROD);
            ValidationException ex = assertThrows(ValidationException.class,
                () -> shopOrderService.createPayOrder(payOrder("MOCK_PAY", null), null, null));
            assertEquals("非法的支付方式!", ex.getMessage());
        }
    }

    @Test
    void shouldRejectWhenDiscountOverTotalInParamCheck() {
        PayOrder order = payOrder("WX_PAY", "WX");
        order.setDiscountAmount(new BigDecimal("101"));
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            assertThrows(ValidationException.class, () -> shopOrderService.createPayOrder(order, null, null));
        }
    }

    @Test
    void shouldRejectWhenDiscountNegativeInParamCheck() {
        PayOrder order = payOrder("WX_PAY", "WX");
        order.setDiscountAmount(new BigDecimal("-1"));
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            assertThrows(ValidationException.class, () -> shopOrderService.createPayOrder(order, null, null));
        }
    }

    @Test
    void shouldRejectWhenPaymentNegativeInParamCheck() {
        PayOrder order = payOrder("WX_PAY", "WX");
        order.setPaymentAmount(new BigDecimal("-1"));
        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            assertThrows(ValidationException.class, () -> shopOrderService.createPayOrder(order, null, null));
        }
    }

    // ==================== managerPayRefund ====================

    @Test
    void shouldRejectRefundWhenEntityNullOrOrderNoBlank() {
        assertThrows(ValidationException.class, () -> shopOrderService.managerPayRefund(null, null, null, null, null));
        assertThrows(ValidationException.class, () -> shopOrderService.managerPayRefund(new PayOrder(), null, null, null, null));
    }

    @Test
    void shouldRejectRefundWhenOrderNotExist() {
        when(payOrderService.selectOneByEntity(any())).thenReturn(null);
        assertThrows(ValidationException.class,
            () -> shopOrderService.managerPayRefund(payOrder("WX_PAY", "WX"), null, null, null, null));
    }

    @Test
    void shouldRejectRefundWhenStatusNotPaid() {
        PayOrder order = lastOrder("PAYING", "WX_PAY", "O001");
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        ValidationException ex = assertThrows(ValidationException.class,
            () -> shopOrderService.managerPayRefund(payOrder("WX_PAY", "WX"), null, null, null, null));
        assertEquals("订单在 支付中 情况下不可退", ex.getMessage());
    }

    @Test
    void shouldReleasePointsAndRethrowWhenFullRefundReleaseFailed() {
        PayOrder order = lastOrder("PAID", "MOCK_PAY", "O001");
        order.setPoints(BigDecimal.ONE);
        order.setPaymentAmount(new BigDecimal("100"));
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        when(payConfig.getPointsRefundOnRefundEnable()).thenReturn(1);
        doThrow(new RuntimeException("points down")).when(consumeService).releaseConsume(eq("O001"), anyString());

        assertThrows(RuntimeException.class,
            () -> shopOrderService.managerPayRefund(payOrder("MOCK_PAY", null), null, "R1", "reason", null));
    }

    @Test
    void shouldRefundMockPayFullOrder() {
        PayOrder order = lastOrder("PAID", "MOCK_PAY", "O001");
        order.setPoints(BigDecimal.ONE);
        order.setPaymentAmount(new BigDecimal("100"));
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        when(payConfig.getPointsRefundOnRefundEnable()).thenReturn(1);

        String result = shopOrderService.managerPayRefund(payOrder("MOCK_PAY", null), null, "R1", null, null);

        assertEquals("模拟支付订单退款已完成", result);
        verify(consumeService).releaseConsume(eq("O001"), eq("发起退款"));
        verify(payOrderService).update(order);
        assertEquals("REFUNDED", order.getPayStatus());
    }

    @Test
    void shouldRefundWxPayFullOrderWithSwitchOff() {
        PayOrder order = lastOrder("PAID", "WX_PAY", "O001");
        order.setPoints(BigDecimal.ONE);
        order.setPaymentAmount(new BigDecimal("100"));
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        when(payConfig.getPointsRefundOnRefundEnable()).thenReturn(0);
        when(wxpayHelper.wxTradeRefund(any(), Mockito.<BigDecimal>isNull(), eq("R1"), eq("发起退款"))).thenReturn("wx result");

        String result = shopOrderService.managerPayRefund(payOrder("WX_PAY", "WX"), null, "R1", null, null);

        assertEquals("wx result", result);
        verify(payOrderService).update(order);
        Mockito.verify(consumeService, Mockito.never()).releaseConsume(anyString(), anyString());
    }

    @Test
    void shouldRejectFullRefundForUnsupportedPayMethod() {
        PayOrder order = lastOrder("PAID", "ALI_PAY", "O001");
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        assertThrows(ValidationException.class,
            () -> shopOrderService.managerPayRefund(payOrder("ALI_PAY", "PC"), null, "R1", null, null));
    }

    @Test
    void shouldRejectSubRefundWhenSpiMissing() {
        PayOrder order = lastOrder("PAID", "WX_PAY", "O001");
        order.setPaymentAmount(new BigDecimal("100"));
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        removeSpi();
        assertThrows(ValidationException.class,
            () -> shopOrderService.managerPayRefund(payOrder("WX_PAY", "WX"), BigDecimal.ONE, "R1", null, "S001"));
    }

    @Test
    void shouldRejectSubRefundWhenSubOrderNotExist() {
        PayOrder order = lastOrder("PAID", "WX_PAY", "O001");
        order.setPaymentAmount(new BigDecimal("100"));
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        when(payOrderSpi.getOrderInfoForPay("S001")).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> shopOrderService.managerPayRefund(payOrder("WX_PAY", "WX"), BigDecimal.ONE, null, null, "S001"));
        assertEquals("子单 S001 不存在", ex.getMessage());
        // refundNo 为空时自动生成
        Mockito.verify(payOrderSpi, Mockito.never()).updateOrderToPaid(any());
    }

    @Test
    void shouldRejectSubRefundWhenAmountOverRefundable() {
        PayOrder order = lastOrder("PAID", "WX_PAY", "O001");
        order.setPaymentAmount(new BigDecimal("100"));
        order.setRefundedAmount(new BigDecimal("90"));
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        OrderInfoForPay subOrder = orderInfo("PAID");
        when(payOrderSpi.getOrderInfoForPay("S001")).thenReturn(subOrder);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> shopOrderService.managerPayRefund(payOrder("WX_PAY", "WX"), new BigDecimal("20"), "R1", null, "S001"));
        assertEquals("退款金额超出可退金额，已退：90，本次退：20，订单总额：100", ex.getMessage());
    }

    @Test
    void shouldRefundMockPaySubOrder() {
        PayOrder order = lastOrder("PAID", "MOCK_PAY", "O001");
        order.setPaymentAmount(new BigDecimal("100"));
        order.setRefundedAmount(BigDecimal.ZERO);
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        OrderInfoForPay subOrder = orderInfo("PAID");
        subOrder.setPoints(BigDecimal.ONE);
        when(payOrderSpi.getOrderInfoForPay("S001")).thenReturn(subOrder);
        when(payConfig.getPointsRefundOnRefundEnable()).thenReturn(1);

        String result = shopOrderService.managerPayRefund(payOrder("MOCK_PAY", null), BigDecimal.TEN, "R1", "reason", "S001");

        assertEquals("模拟支付订单退款已完成", result);
        verify(pointsRefundService).refund(any());
        verify(payOrderService).update(order);
        assertEquals(0, order.getRefundedAmount().compareTo(BigDecimal.TEN));
    }

    @Test
    void shouldRethrowWhenSubRefundPointsFailed() {
        PayOrder order = lastOrder("PAID", "MOCK_PAY", "O001");
        order.setPaymentAmount(new BigDecimal("100"));
        order.setRefundedAmount(BigDecimal.ZERO);
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        OrderInfoForPay subOrder = orderInfo("PAID");
        subOrder.setPoints(BigDecimal.ONE);
        when(payOrderSpi.getOrderInfoForPay("S001")).thenReturn(subOrder);
        when(payConfig.getPointsRefundOnRefundEnable()).thenReturn(1);
        doThrow(new RuntimeException("points down")).when(pointsRefundService).refund(any());

        assertThrows(RuntimeException.class,
            () -> shopOrderService.managerPayRefund(payOrder("MOCK_PAY", null), BigDecimal.TEN, "R1", null, "S001"));
    }

    @Test
    void shouldRefundWxPaySubOrderWithSwitchOff() {
        PayOrder order = lastOrder("PAID", "WX_PAY", "O001");
        order.setPaymentAmount(new BigDecimal("100"));
        order.setRefundedAmount(BigDecimal.ZERO);
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        OrderInfoForPay subOrder = orderInfo("PAID");
        subOrder.setPoints(BigDecimal.ONE);
        when(payOrderSpi.getOrderInfoForPay("S001")).thenReturn(subOrder);
        when(payConfig.getPointsRefundOnRefundEnable()).thenReturn(0);
        when(wxpayHelper.wxTradeRefund(any(), eq(BigDecimal.TEN), eq("R1"), anyString())).thenReturn("wx sub refund");

        String result = shopOrderService.managerPayRefund(payOrder("WX_PAY", "WX"), BigDecimal.TEN, "R1", null, "S001");

        assertEquals("wx sub refund", result);
        Mockito.verify(pointsRefundService, Mockito.never()).refund(any());
        verify(payOrderService).update(order);
    }

    @Test
    void shouldRefundSubOrderWithoutPoints() {
        PayOrder order = lastOrder("PAID", "MOCK_PAY", "O001");
        order.setPaymentAmount(new BigDecimal("100"));
        order.setRefundedAmount(BigDecimal.ZERO);
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        when(payOrderSpi.getOrderInfoForPay("S001")).thenReturn(orderInfo("PAID"));

        String result = shopOrderService.managerPayRefund(payOrder("MOCK_PAY", null), BigDecimal.TEN, "R1", null, "S001");

        assertEquals("模拟支付订单退款已完成", result);
        verify(pointsRefundService, Mockito.never()).refund(any());
    }

    @Test
    void shouldRejectSubRefundForUnsupportedPayMethod() {
        PayOrder order = lastOrder("PAID", "ALI_PAY", "O001");
        order.setPaymentAmount(new BigDecimal("100"));
        order.setRefundedAmount(BigDecimal.ZERO);
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        OrderInfoForPay subOrder = orderInfo("PAID");
        when(payOrderSpi.getOrderInfoForPay("S001")).thenReturn(subOrder);

        assertThrows(ValidationException.class,
            () -> shopOrderService.managerPayRefund(payOrder("ALI_PAY", "PC"), BigDecimal.TEN, "R1", null, "S001"));
    }

    @Test
    void shouldFillDefaultAmountsInParamCheck() {
        PayOrder order = payOrder("WX_PAY", "WX");
        order.setDiscountAmount(null);
        order.setPaymentAmount(null);
        when(payOrderService.getActivePayOrder(any())).thenReturn(List.of());
        when(wxpayHelper.pay(any(), any(), any())).thenReturn(new PayOrderDto());

        try (MockedStatic<IdentityContext> ignored = identity("T001", "U001")) {
            shopOrderService.createPayOrder(order, null, null);
        }
        assertEquals(0, order.getDiscountAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, order.getPaymentAmount().compareTo(BigDecimal.ZERO));
    }

    @Test
    void shouldInitRefundedAmountAndPointsWhenNull() {
        PayOrder order = lastOrder("PAID", "MOCK_PAY", "O001");
        order.setPaymentAmount(new BigDecimal("100"));
        ReflectionTestUtils.setField(order, "refundedAmount", null);
        ReflectionTestUtils.setField(order, "points", null);
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);

        String result = shopOrderService.managerPayRefund(payOrder("MOCK_PAY", null), null, "R1", null, null);

        assertEquals("模拟支付订单退款已完成", result);
        assertEquals(0, order.getRefundedAmount().compareTo(order.getPaymentAmount()));
        Mockito.verify(consumeService, Mockito.never()).releaseConsume(anyString(), anyString());
    }

}
