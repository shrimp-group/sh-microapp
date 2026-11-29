package com.wkclz.micro.pay.helper;

import com.github.binarywang.wxpay.bean.notify.WxPayNotifyV3Result;
import com.github.binarywang.wxpay.bean.notify.WxPayNotifyResponse;
import com.github.binarywang.wxpay.bean.notify.WxPayRefundNotifyV3Result;
import com.github.binarywang.wxpay.bean.result.WxPayOrderQueryV3Result;
import com.github.binarywang.wxpay.bean.result.WxPayRefundV3Result;
import com.github.binarywang.wxpay.bean.result.WxPayUnifiedOrderV3Result;
import com.github.binarywang.wxpay.config.WxPayConfig;
import com.github.binarywang.wxpay.exception.WxPayException;
import com.github.binarywang.wxpay.service.WxPayService;
import com.wkclz.core.base.R;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.pay.bean.dto.PayOrderDto;
import com.wkclz.micro.pay.bean.entity.PayOrder;
import com.wkclz.micro.pay.cache.WxpayClientCache;
import com.wkclz.micro.pay.service.PayOrderService;
import com.wkclz.micro.pay.spi.PayOrderSpi;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.time.LocalDateTime;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 微信支付 helper 单元测试（外部 SDK 全部 mock，不发起真实调用）
 */
@ExtendWith(MockitoExtension.class)
class WxpayHelperTest {

    @Mock
    private PayOrderSpi payOrderSpi;
    @Mock
    private PayOrderService payOrderService;
    @Mock
    private WxpayClientCache wxpayClientCache;
    @Mock
    private WxPayService wxPayService;
    @Mock
    private WxPayConfig wxPayConfig;

    @InjectMocks
    private WxpayHelper wxpayHelper;

    private static String privateKeyString;

    @BeforeAll
    static void generateKey() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(1024);
        KeyPair keyPair = generator.generateKeyPair();
        PrivateKey privateKey = keyPair.getPrivate();
        privateKeyString = Base64.getEncoder().encodeToString(privateKey.getEncoded());
    }

    private PayOrder payOrder() {
        PayOrder order = new PayOrder();
        order.setOrderNo("O001");
        order.setOutTradeNo("O001");
        order.setTenantCode("T001");
        order.setPayStatus("PAYING");
        order.setPayMethod("WX_PAY");
        order.setPaymentAmount(new BigDecimal("100"));
        order.setBody("body");
        order.setDetail("detail");
        return order;
    }

    // ==================== pay ====================

    @Test
    void shouldRejectPayWhenNotWxLogin() {
        try (MockedStatic<IdentityContext> ignored = Mockito.mockStatic(IdentityContext.class)) {
            ValidationException ex = assertThrows(ValidationException.class,
                () -> wxpayHelper.pay(payOrder(), new MockHttpServletRequest(), null));
            assertEquals("非微信登录，无法支付", ex.getMessage());
        }
    }

    @Test
    void shouldPayAndReturnJsapiResult() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.getConfig()).thenReturn(wxPayConfig);
        when(wxPayConfig.getAppId()).thenReturn("wx-app");
        when(wxPayConfig.getMchId()).thenReturn("mch");
        when(wxPayConfig.getNotifyUrl()).thenReturn("https://x.com/{tenantCode}/{appid}/notify");
        when(wxPayConfig.getPrivateKeyString()).thenReturn(privateKeyString);
        WxPayUnifiedOrderV3Result result = new WxPayUnifiedOrderV3Result();
        result.setPrepayId("prepay-1");
        when(wxPayService.unifiedOrderV3(any(), any())).thenReturn(result);

        PayOrderDto dto;
        try (MockedStatic<IdentityContext> ignored = Mockito.mockStatic(IdentityContext.class)) {
            Mockito.when(IdentityContext.getAttribute("open-id")).thenReturn("openid-1");
            dto = wxpayHelper.pay(payOrder(), request, null);
        }

        assertEquals("prepay-1", dto.getWxpayUrl());
        assertNotNull(dto.getJsapiResult());
        assertEquals("prepay-1", dto.getJsapiResult().get("prepayId"));
    }

    @Test
    void shouldRejectPayWhenWxpayError() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.getConfig()).thenReturn(wxPayConfig);
        when(wxPayConfig.getAppId()).thenReturn("wx-app");
        when(wxPayConfig.getMchId()).thenReturn("mch");
        when(wxPayConfig.getNotifyUrl()).thenReturn("https://x.com/notify");
        when(wxPayService.unifiedOrderV3(any(), any())).thenThrow(new WxPayException("wx error"));

        try (MockedStatic<IdentityContext> ignored = Mockito.mockStatic(IdentityContext.class)) {
            Mockito.when(IdentityContext.getAttribute("open-id")).thenReturn("openid-1");
            ValidationException ex = assertThrows(ValidationException.class,
                () -> wxpayHelper.pay(payOrder(), new MockHttpServletRequest(), null));
            assertEquals("wx error", ex.getMessage());
        }
    }

    @Test
    void shouldRejectPayWhenUnifiedOrderResultNull() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.getConfig()).thenReturn(wxPayConfig);
        when(wxPayConfig.getAppId()).thenReturn("wx-app");
        when(wxPayConfig.getMchId()).thenReturn("mch");
        when(wxPayConfig.getNotifyUrl()).thenReturn("https://x.com/notify");
        when(wxPayService.unifiedOrderV3(any(), any())).thenReturn(null);

        try (MockedStatic<IdentityContext> ignored = Mockito.mockStatic(IdentityContext.class)) {
            Mockito.when(IdentityContext.getAttribute("open-id")).thenReturn("openid-1");
            ValidationException ex = assertThrows(ValidationException.class,
                () -> wxpayHelper.pay(payOrder(), new MockHttpServletRequest(), null));
            assertEquals("系统错误，发起支付失败", ex.getMessage());
        }
    }

    // ==================== payClose ====================

    @Test
    void shouldReturnErrorWhenQueryOrderFailed() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.queryOrderV3(any())).thenThrow(new WxPayException("query fail"));

        R result = wxpayHelper.payClose(payOrder());

        assertTrue(result.getCode() != 200);
    }

    @Test
    void shouldReturnErrorWhenAlreadyPaid() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        WxPayOrderQueryV3Result queryResult = new WxPayOrderQueryV3Result();
        queryResult.setTradeState("SUCCESS");
        when(wxPayService.queryOrderV3(any())).thenReturn(queryResult);

        R result = wxpayHelper.payClose(payOrder());

        assertTrue(result.getCode() != 200);
    }

    @Test
    void shouldReturnOkWhenOrderClosed() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        WxPayOrderQueryV3Result queryResult = new WxPayOrderQueryV3Result();
        queryResult.setTradeState("CLOSED");
        when(wxPayService.queryOrderV3(any())).thenReturn(queryResult);

        R result = wxpayHelper.payClose(payOrder());

        assertEquals(200, result.getCode());
    }

    @Test
    void shouldCloseOrderWhenNotPay() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        WxPayOrderQueryV3Result queryResult = new WxPayOrderQueryV3Result();
        queryResult.setTradeState("NOTPAY");
        when(wxPayService.queryOrderV3(any())).thenReturn(queryResult);
        Mockito.doNothing().when(wxPayService).closeOrderV3(anyString());

        R result = wxpayHelper.payClose(payOrder());

        assertEquals(200, result.getCode());
        Mockito.verify(wxPayService).closeOrderV3("O001");
    }

    @Test
    void shouldReturnErrorWhenCloseOrderFailed() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        WxPayOrderQueryV3Result queryResult = new WxPayOrderQueryV3Result();
        queryResult.setTradeState("NOTPAY");
        when(wxPayService.queryOrderV3(any())).thenReturn(queryResult);
        WxPayException closeError = new WxPayException("close fail");
        closeError.setErrCode("ERROR");
        closeError.setErrCodeDes("close error des");
        doThrow(closeError).when(wxPayService).closeOrderV3(anyString());

        R result = wxpayHelper.payClose(payOrder());

        assertTrue(result.getCode() != 200);
    }

    // ==================== payNotify ====================

    private WxPayNotifyV3Result.DecryptNotifyResult notifyResult(int totalFee) {
        WxPayNotifyV3Result.DecryptNotifyResult decrypt = new WxPayNotifyV3Result.DecryptNotifyResult();
        decrypt.setAppid("wx-app");
        decrypt.setMchid("mch");
        decrypt.setOutTradeNo("O001");
        decrypt.setTransactionId("flow-1");
        decrypt.setTradeType("JSAPI");
        decrypt.setBankType("CMB");
        decrypt.setSuccessTime("2026-01-01T12:00:00+08:00");
        WxPayNotifyV3Result.Amount amount = new WxPayNotifyV3Result.Amount();
        amount.setTotal(totalFee);
        decrypt.setAmount(amount);
        return decrypt;
    }

    @Test
    void shouldRejectPayNotifyWhenSpiMissing() {
        ReflectionTestUtils.setField(wxpayHelper, "payOrderSpi", null);
        assertThrows(ValidationException.class, () -> wxpayHelper.payNotify(payOrder(), notifyResult(10000)));
    }

    @Test
    void shouldIgnorePayNotifyWhenAlreadyPaid() {
        PayOrder order = payOrder();
        order.setPayStatus("PAID");
        order.setPayTime(LocalDateTime.of(2026, 1, 1, 12, 0));

        PayOrder result = wxpayHelper.payNotify(order, notifyResult(10000));

        assertNull(result);
    }

    @Test
    void shouldRejectPayNotifyWhenAmountMismatch() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> wxpayHelper.payNotify(payOrder(), notifyResult(99999)));
        assertTrue(ex.getMessage().contains("异常支付"));
    }

    @Test
    void shouldMarkPaidWhenPayNotifySuccess() {
        PayOrder order = payOrder();
        WxPayNotifyV3Result.DecryptNotifyResult decrypt = notifyResult(10000);
        decrypt.setSceneInfo(null);

        PayOrder result = wxpayHelper.payNotify(order, decrypt);

        assertEquals("PAID", result.getPayStatus());
        assertEquals("flow-1", result.getPayFlowNo());
        assertEquals("wx-app", result.getAppid());
        verify(payOrderSpi).updateOrderToPaid(any());
    }

    @Test
    void shouldContinuePayNotifyWhenSpiUpdateFailed() {
        PayOrder order = payOrder();
        WxPayNotifyV3Result.DecryptNotifyResult decrypt = notifyResult(10000);
        WxPayNotifyV3Result.SceneInfo sceneInfo = new WxPayNotifyV3Result.SceneInfo();
        sceneInfo.setDeviceId("device-1");
        decrypt.setSceneInfo(sceneInfo);
        doThrow(new RuntimeException("spi down")).when(payOrderSpi).updateOrderToPaid(any());

        PayOrder result = wxpayHelper.payNotify(order, decrypt);

        assertEquals("PAID", result.getPayStatus());
        assertEquals("device-1", result.getDeviceInfo());
    }

    // ==================== wxTradeRefund ====================

    private void mockRefundEnv() {
        when(wxpayClientCache.getConfig("T001")).thenReturn(wxpayConfig());
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.getConfig()).thenReturn(wxPayConfig);
        when(wxPayConfig.getAppId()).thenReturn("wx-app");
    }

    private com.wkclz.micro.pay.bean.entity.PayWxpayConfig wxpayConfig() {
        com.wkclz.micro.pay.bean.entity.PayWxpayConfig config = new com.wkclz.micro.pay.bean.entity.PayWxpayConfig();
        config.setTenantCode("T001");
        config.setRefundNotifyUrl("https://x.com/{tenantCode}/{appid}/refund");
        return config;
    }

    @Test
    void shouldRefundFullOrderWithDefaultReason() throws Exception {
        mockRefundEnv();
        WxPayRefundV3Result refundResult = new WxPayRefundV3Result();
        refundResult.setStatus("PROCESSING");
        when(wxPayService.refundV3(any())).thenReturn(refundResult);

        String result = wxpayHelper.wxTradeRefund(payOrder(), null, null, null);

        assertEquals("退款处理中，请等待最终结果！", result);
    }

    @Test
    void shouldRefundPartialOrder() throws Exception {
        mockRefundEnv();
        WxPayRefundV3Result refundResult = new WxPayRefundV3Result();
        refundResult.setStatus("SUCCESS");
        when(wxPayService.refundV3(any())).thenReturn(refundResult);

        String result = wxpayHelper.wxTradeRefund(payOrder(), BigDecimal.TEN, "R1", "part refund");

        assertEquals("微信支付发起退款成功！", result);
    }

    @Test
    void shouldRejectRefundWhenReturnCodeFail() throws Exception {
        mockRefundEnv();
        WxPayException error = new WxPayException("refund fail");
        error.setReturnCode("FAIL");
        error.setReturnMsg("return msg");
        when(wxPayService.refundV3(any())).thenThrow(error);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> wxpayHelper.wxTradeRefund(payOrder(), BigDecimal.TEN, "R1", "reason"));
        assertTrue(ex.getMessage().contains("退款发起失败"));
    }

    @Test
    void shouldRejectRefundWhenResultCodeNotSuccess() throws Exception {
        mockRefundEnv();
        WxPayException error = new WxPayException("refund fail");
        error.setErrCodeDes("err des");
        when(wxPayService.refundV3(any())).thenThrow(error);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> wxpayHelper.wxTradeRefund(payOrder(), BigDecimal.TEN, "R1", "reason"));
        assertTrue(ex.getMessage().contains("退款发起失败"));
    }

    @Test
    void shouldRejectRefundWhenOtherWxpayError() throws Exception {
        mockRefundEnv();
        WxPayException error = new WxPayException("refund fail");
        error.setResultCode("SUCCESS");
        error.setReturnMsg("return msg fail");
        when(wxPayService.refundV3(any())).thenThrow(error);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> wxpayHelper.wxTradeRefund(payOrder(), BigDecimal.TEN, "R1", "reason"));
        assertEquals("return msg fail", ex.getMessage());
    }

    @Test
    void shouldRejectRefundWhenResultNull() throws Exception {
        mockRefundEnv();
        when(wxPayService.refundV3(any())).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class,
            () -> wxpayHelper.wxTradeRefund(payOrder(), BigDecimal.TEN, "R1", "reason"));
        assertEquals("系统错误，微信支付发起退款失败", ex.getMessage());
    }

    @Test
    void shouldRejectRefundWhenUnknownStatus() throws Exception {
        mockRefundEnv();
        WxPayRefundV3Result refundResult = new WxPayRefundV3Result();
        refundResult.setStatus("CLOSED");
        when(wxPayService.refundV3(any())).thenReturn(refundResult);

        assertThrows(ValidationException.class,
            () -> wxpayHelper.wxTradeRefund(payOrder(), BigDecimal.TEN, "R1", "reason"));
    }

    // ==================== wxRefundNotify ====================

    private WxPayRefundNotifyV3Result refundNotify(String refundStatus, String outTradeNo) {
        WxPayRefundNotifyV3Result.DecryptNotifyResult decrypt = new WxPayRefundNotifyV3Result.DecryptNotifyResult();
        decrypt.setRefundStatus(refundStatus);
        decrypt.setOutTradeNo(outTradeNo);
        WxPayRefundNotifyV3Result result = new WxPayRefundNotifyV3Result();
        result.setResult(decrypt);
        return result;
    }

    @Test
    void shouldRejectRefundNotifyWhenSpiMissing() {
        ReflectionTestUtils.setField(wxpayHelper, "payOrderSpi", null);
        assertThrows(ValidationException.class, () -> wxpayHelper.wxRefundNotify(refundNotify("SUCCESS", "O001")));
    }

    @Test
    void shouldReturnFailWhenRefundFailed() {
        String result = wxpayHelper.wxRefundNotify(refundNotify("FAIL", "O001"));
        assertEquals(WxPayNotifyResponse.fail("失败"), result);
    }

    @Test
    void shouldRejectRefundNotifyWhenOutTradeNoBlank() {
        assertThrows(ValidationException.class, () -> wxpayHelper.wxRefundNotify(refundNotify("SUCCESS", " ")));
    }

    @Test
    void shouldRejectRefundNotifyWhenOrderNotExist() {
        when(payOrderService.selectOneByEntity(any())).thenReturn(null);
        ValidationException ex = assertThrows(ValidationException.class,
            () -> wxpayHelper.wxRefundNotify(refundNotify("SUCCESS", "O001")));
        assertTrue(ex.getMessage().contains("不存在"));
    }

    @Test
    void shouldMarkRefundedWhenRefundNotifySuccess() {
        PayOrder order = payOrder();
        order.setPayStatus("PAID");
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);

        String result = wxpayHelper.wxRefundNotify(refundNotify("SUCCESS", "O001"));

        assertEquals(WxPayNotifyResponse.success("成功"), result);
        assertEquals("REFUNDED", order.getPayStatus());
        verify(payOrderSpi).updateOrderToRefunded("O001");
        verify(payOrderService).update(order);
    }

    @Test
    void shouldContinueRefundNotifyWhenSpiUpdateFailed() {
        PayOrder order = payOrder();
        order.setPayStatus("PAID");
        when(payOrderService.selectOneByEntity(any())).thenReturn(order);
        doThrow(new RuntimeException("spi down")).when(payOrderSpi).updateOrderToRefunded(anyString());

        String result = wxpayHelper.wxRefundNotify(refundNotify("SUCCESS", "O001"));

        assertEquals(WxPayNotifyResponse.success("成功"), result);
        verify(payOrderService).update(order);
    }

    @Test
    void shouldReturnFailWhenRefundNotifyUnknownStatus() {
        String result = wxpayHelper.wxRefundNotify(refundNotify("PROCESSING", "O001"));
        assertEquals(WxPayNotifyResponse.fail("未知的回调"), result);
    }

    // ==================== getRequestHeader ====================

    @Test
    void shouldRejectGetRequestHeaderWhenRequestNull() {
        assertThrows(ValidationException.class, () -> WxpayHelper.getRequestHeader(null));
    }

    @Test
    void shouldBuildSignatureHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Wechatpay-Signature", "sign");
        request.addHeader("Wechatpay-Nonce", "nonce");
        request.addHeader("Wechatpay-Serial", "serial");
        request.addHeader("Wechatpay-Timestamp", "1700000000");

        var header = WxpayHelper.getRequestHeader(request);

        assertEquals("sign", header.getSignature());
        assertEquals("nonce", header.getNonce());
        assertEquals("serial", header.getSerial());
        assertEquals("1700000000", header.getTimeStamp());
    }

}
