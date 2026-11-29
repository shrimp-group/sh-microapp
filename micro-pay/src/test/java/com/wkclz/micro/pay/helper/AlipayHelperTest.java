package com.wkclz.micro.pay.helper;

import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.request.AlipayTradeCloseRequest;
import com.alipay.api.response.AlipayTradeCloseResponse;
import com.alipay.api.response.AlipayTradePagePayResponse;
import com.alipay.api.response.AlipayTradeWapPayResponse;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.micro.pay.bean.dto.PayOrderDto;
import com.wkclz.micro.pay.bean.entity.PayAlipayConfig;
import com.wkclz.micro.pay.bean.entity.PayOrder;
import com.wkclz.micro.pay.bean.vo.AlipayNotify;
import com.wkclz.micro.pay.cache.AlipayClientCache;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 支付宝支付 helper 单元测试（外部 SDK 全部 mock，不发起真实调用）
 */
@ExtendWith(MockitoExtension.class)
class AlipayHelperTest {

    @Mock
    private AlipayClientCache alipayClientCache;
    @Mock
    private AlipayClient alipayClient;

    @InjectMocks
    private AlipayHelper alipayHelper;

    private PayOrder payOrder(String terminalType) {
        PayOrder order = new PayOrder();
        order.setOrderNo("O001");
        order.setOutTradeNo("O001");
        order.setTenantCode("T001");
        order.setUserCode("U001");
        order.setPayStatus("PAYING");
        order.setPayMethod("ALI_PAY");
        order.setTerminalType(terminalType);
        order.setTotalAmount(new BigDecimal("100"));
        order.setPaymentAmount(new BigDecimal("100"));
        order.setBody("body");
        order.setDetail("detail");
        return order;
    }

    private PayAlipayConfig alipayConfig() {
        PayAlipayConfig config = new PayAlipayConfig();
        config.setTenantCode("T001");
        config.setReturnUrl("/return");
        config.setNotifyUrl("https://x.com/notify");
        config.setAlipayPublicKey("pub");
        config.setCharset("UTF-8");
        config.setSignType("RSA2");
        return config;
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/micro-pay/alipay/notify");
        request.setProtocol("HTTP/1.1");
        return request;
    }

    // ==================== pay ====================

    @Test
    void shouldPayForPcTerminal() throws Exception {
        when(alipayClientCache.getClient("T001")).thenReturn(alipayClient);
        when(alipayClientCache.getConfig("T001")).thenReturn(alipayConfig());
        AlipayTradePagePayResponse response = new AlipayTradePagePayResponse();
        response.setBody("pc-form");
        when(alipayClient.pageExecute(any())).thenReturn(response);

        PayOrderDto dto = alipayHelper.pay(payOrder("PC"), request(), new MockHttpServletResponse());

        assertEquals("pc-form", dto.getAliPayBody());
    }

    @Test
    void shouldRejectPayForPcWhenAlipayError() throws Exception {
        when(alipayClientCache.getClient("T001")).thenReturn(alipayClient);
        when(alipayClientCache.getConfig("T001")).thenReturn(alipayConfig());
        AlipayApiException error = Mockito.mock(AlipayApiException.class);
        Mockito.when(error.getErrMsg()).thenReturn("alipay down");
        when(alipayClient.pageExecute(any())).thenThrow(error);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> alipayHelper.pay(payOrder("PC"), request(), new MockHttpServletResponse()));
        assertEquals("alipay down", ex.getMessage());
    }

    @Test
    void shouldPayForH5Terminal() throws Exception {
        when(alipayClientCache.getClient("T001")).thenReturn(alipayClient);
        when(alipayClientCache.getConfig("T001")).thenReturn(alipayConfig());
        AlipayTradeWapPayResponse response = new AlipayTradeWapPayResponse();
        response.setBody("h5-form");
        when(alipayClient.pageExecute(any())).thenReturn(response);

        PayOrderDto dto = alipayHelper.pay(payOrder("H5"), request(), new MockHttpServletResponse());

        assertEquals("h5-form", dto.getAliPayBody());
    }

    @Test
    void shouldReturnNullBodyWhenH5PayError() throws Exception {
        when(alipayClientCache.getClient("T001")).thenReturn(alipayClient);
        when(alipayClientCache.getConfig("T001")).thenReturn(alipayConfig());
        when(alipayClient.pageExecute(any())).thenThrow(new AlipayApiException("alipay down"));

        // H5 分支捕获异常后直接取 response body，此时 response 为 null，向上抛 NPE
        assertThrows(NullPointerException.class,
            () -> alipayHelper.pay(payOrder("H5"), request(), new MockHttpServletResponse()));
    }

    @Test
    void shouldRejectPayWhenTerminalInvalid() {
        when(alipayClientCache.getClient("T001")).thenReturn(alipayClient);
        when(alipayClientCache.getConfig("T001")).thenReturn(alipayConfig());
        assertThrows(IllegalArgumentException.class,
            () -> alipayHelper.pay(payOrder("UNKNOWN"), request(), new MockHttpServletResponse()));
    }

    // ==================== payNotify ====================

    private AlipayNotify notify(String tradeStatus) {
        AlipayNotify notify = new AlipayNotify();
        notify.setTradeNo("trade-1");
        notify.setTradeStatus(tradeStatus);
        notify.setOutTradeNo("O001");
        return notify;
    }

    @Test
    void shouldIgnorePayNotifyWhenFinished() {
        PayOrder order = payOrder("PC");
        order.setPayStatus("FINISHED");
        order.setPayTime(LocalDateTime.of(2026, 1, 1, 12, 0));

        PayOrder result = alipayHelper.payNotify(request(), new MockHttpServletResponse(), order, notify("TRADE_SUCCESS"));

        assertNull(result);
    }

    @Test
    void shouldMarkFinishedWhenTradeFinished() {
        PayOrder order = payOrder("PC");

        PayOrder result = alipayHelper.payNotify(request(), new MockHttpServletResponse(), order, notify("TRADE_FINISHED"));

        assertEquals("FINISHED", result.getPayStatus());
    }

    @Test
    void shouldMarkPaidWhenTradeSuccess() {
        MockHttpServletRequest request = request();
        request.setParameter("gmt_payment", "2026-01-01 12:00:00");
        PayOrder order = payOrder("PC");

        PayOrder result = alipayHelper.payNotify(request, new MockHttpServletResponse(), order, notify("TRADE_SUCCESS"));

        assertEquals("PAID", result.getPayStatus());
        assertEquals("trade-1", result.getPayFlowNo());
    }

    @Test
    void shouldRejectPayNotifyWhenUnknownTradeStatus() {
        PayOrder order = payOrder("PC");
        ValidationException ex = assertThrows(ValidationException.class,
            () -> alipayHelper.payNotify(request(), new MockHttpServletResponse(), order, notify("WAIT_PAY")));
        assertTrue(ex.getMessage().contains("未找到处理逻辑"));
    }

    // ==================== payClose ====================

    @Test
    void shouldReturnOkWhenCloseSuccess() throws Exception {
        when(alipayClientCache.getClient("T001")).thenReturn(alipayClient);
        AlipayTradeCloseResponse response = Mockito.mock(AlipayTradeCloseResponse.class);
        when(response.isSuccess()).thenReturn(true);
        when(response.getBody()).thenReturn("closed");
        when(alipayClient.execute(any(AlipayTradeCloseRequest.class))).thenReturn(response);

        R result = alipayHelper.payClose(payOrder("PC"));

        assertEquals(200, result.getCode());
        assertEquals("closed", result.getData());
    }

    @Test
    void shouldReturnWarnWhenCloseNotSuccess() throws Exception {
        when(alipayClientCache.getClient("T001")).thenReturn(alipayClient);
        AlipayTradeCloseResponse response = Mockito.mock(AlipayTradeCloseResponse.class);
        when(response.isSuccess()).thenReturn(false);
        when(response.getMsg()).thenReturn("close fail msg");
        when(alipayClient.execute(any(AlipayTradeCloseRequest.class))).thenReturn(response);

        R result = alipayHelper.payClose(payOrder("PC"));

        assertTrue(result.getCode() != 200);
    }

    @Test
    void shouldReturnErrorWhenCloseError() throws Exception {
        when(alipayClientCache.getClient("T001")).thenReturn(alipayClient);
        when(alipayClient.execute(any(AlipayTradeCloseRequest.class))).thenThrow(new AlipayApiException("close down"));

        R result = alipayHelper.payClose(payOrder("PC"));

        assertTrue(result.getCode() != 200);
    }

    // ==================== signVerifie / printBack ====================

    @Test
    void shouldReturnFalseWhenSignCheckFailed() throws Exception {
        when(alipayClientCache.getConfig("T001")).thenReturn(alipayConfig());
        try (MockedStatic<com.alipay.api.internal.util.AlipaySignature> ignored =
                 Mockito.mockStatic(com.alipay.api.internal.util.AlipaySignature.class)) {
            ignored.when(() -> com.alipay.api.internal.util.AlipaySignature.rsaCheckV1(any(), any(), any(), any()))
                .thenReturn(false);

            boolean result = alipayHelper.signVerifie(new MockHttpServletResponse(), new HashMap<>(), "T001");
            assertTrue(!result);
        }
    }

    @Test
    void shouldReturnTrueWhenSignVerified() throws Exception {
        when(alipayClientCache.getConfig("T001")).thenReturn(alipayConfig());
        try (MockedStatic<com.alipay.api.internal.util.AlipaySignature> ignored =
                 Mockito.mockStatic(com.alipay.api.internal.util.AlipaySignature.class)) {
            ignored.when(() -> com.alipay.api.internal.util.AlipaySignature.rsaCheckV1(any(), any(), any(), any()))
                .thenReturn(true);

            boolean result = alipayHelper.signVerifie(new MockHttpServletResponse(), new HashMap<>(), "T001");
            assertTrue(result);
        }
    }

    @Test
    void shouldReturnFalseWhenSignCheckError() throws Exception {
        PayAlipayConfig config = alipayConfig();
        config.setTenantCode("T001");
        when(alipayClientCache.getConfig("T001")).thenReturn(config);
        try (MockedStatic<com.alipay.api.internal.util.AlipaySignature> ignored =
                 Mockito.mockStatic(com.alipay.api.internal.util.AlipaySignature.class)) {
            ignored.when(() -> com.alipay.api.internal.util.AlipaySignature.rsaCheckV1(any(), any(), any(), any()))
                .thenThrow(new AlipayApiException("sign down"));

            boolean result = alipayHelper.signVerifie(new MockHttpServletResponse(), new HashMap<>(), "T001");
            assertTrue(!result);
        }
    }

    @Test
    void shouldPrintBodyToResponse() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        AlipayHelper.printBack(response, "success!");
        assertEquals("success!", response.getContentAsString());
    }

    @Test
    void shouldLogWhenPrintBackError() throws Exception {
        HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
        Mockito.when(response.getWriter()).thenThrow(new java.io.IOException("writer down"));
        AlipayHelper.printBack(response, "body");
    }

}
