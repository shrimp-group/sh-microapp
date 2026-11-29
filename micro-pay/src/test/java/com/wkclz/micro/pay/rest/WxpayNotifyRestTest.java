package com.wkclz.micro.pay.rest;

import com.github.binarywang.wxpay.bean.notify.WxPayNotifyResponse;
import com.github.binarywang.wxpay.bean.notify.WxPayNotifyV3Result;
import com.github.binarywang.wxpay.bean.notify.WxPayRefundNotifyV3Result;
import com.github.binarywang.wxpay.service.WxPayService;
import com.wkclz.micro.pay.bean.entity.PayOrder;
import com.wkclz.micro.pay.cache.WxpayClientCache;
import com.wkclz.micro.pay.helper.WxpayHelper;
import com.wkclz.micro.pay.rest.notify.WxpayNotifyRest;
import com.wkclz.micro.pay.service.PayOrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 微信支付回调 REST 单元测试（SDK 与 Service 全部 mock）
 */
@ExtendWith(MockitoExtension.class)
class WxpayNotifyRestTest {

    @Mock
    private WxpayHelper wxpayHelper;
    @Mock
    private PayOrderService payOrderService;
    @Mock
    private WxpayClientCache wxpayClientCache;
    @Mock
    private WxPayService wxPayService;

    @InjectMocks
    private WxpayNotifyRest rest;

    private WxPayNotifyV3Result payNotifyResult(String outTradeNo, String tradeState) {
        WxPayNotifyV3Result.DecryptNotifyResult decrypt = new WxPayNotifyV3Result.DecryptNotifyResult();
        decrypt.setOutTradeNo(outTradeNo);
        decrypt.setTradeState(tradeState);
        WxPayNotifyV3Result result = new WxPayNotifyV3Result();
        result.setResult(decrypt);
        return result;
    }

    private PayOrder payOrder() {
        PayOrder order = new PayOrder();
        order.setOrderNo("O001");
        order.setOutTradeNo("O001");
        return order;
    }

    @Test
    void shouldFailWhenOutTradeNoBlank() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.parseOrderNotifyV3Result(anyString(), any())).thenReturn(payNotifyResult(null, "SUCCESS"));

        String result = rest.publicWxpayNotifyTenant(
            new MockHttpServletRequest(), "T001", "wx-app", "{}");

        assertEquals(WxPayNotifyResponse.fail("支付回调，订单号不存在!"), result);
    }

    @Test
    void shouldFailWhenTradeNotSuccess() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.parseOrderNotifyV3Result(anyString(), any())).thenReturn(payNotifyResult("O001", "CLOSED"));

        String result = rest.publicWxpayNotifyTenant(
            new MockHttpServletRequest(), "T001", "wx-app", "{}");

        assertEquals(WxPayNotifyResponse.fail("O001: 支付未成功!"), result);
    }

    @Test
    void shouldFailWhenOrderNotExist() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.parseOrderNotifyV3Result(anyString(), any())).thenReturn(payNotifyResult("O001", "SUCCESS"));
        when(payOrderService.getPayOrderByOutTradeNo("O001")).thenReturn(null);

        String result = rest.publicWxpayNotifyTenant(
            new MockHttpServletRequest(), "T001", "wx-app", "{}");

        assertEquals(WxPayNotifyResponse.fail("支付回调，订单不存在!"), result);
    }

    @Test
    void shouldReturnSuccessWhenPayNotifyIgnored() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.parseOrderNotifyV3Result(anyString(), any())).thenReturn(payNotifyResult("O001", "SUCCESS"));
        when(payOrderService.getPayOrderByOutTradeNo("O001")).thenReturn(payOrder());
        when(wxpayHelper.payNotify(any(), any())).thenReturn(null);

        String result = rest.publicWxpayNotifyTenant(
            new MockHttpServletRequest(), "T001", "wx-app", "{}");

        assertEquals(WxPayNotifyResponse.success("success"), result);
    }

    @Test
    void shouldUpdateOrderWhenPayNotifySuccess() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        when(wxPayService.parseOrderNotifyV3Result(anyString(), any())).thenReturn(payNotifyResult("O001", "SUCCESS"));
        PayOrder order = payOrder();
        when(payOrderService.getPayOrderByOutTradeNo("O001")).thenReturn(order);
        when(wxpayHelper.payNotify(any(), any())).thenReturn(order);

        String result = rest.publicWxpayNotifyTenant(
            new MockHttpServletRequest(), "T001", "wx-app", "{}");

        assertEquals(WxPayNotifyResponse.success("success"), result);
        verify(payOrderService).update(order);
    }

    @Test
    void shouldForwardRefundNotify() throws Exception {
        when(wxpayClientCache.getClient("T001")).thenReturn(wxPayService);
        WxPayRefundNotifyV3Result.DecryptNotifyResult decrypt = new WxPayRefundNotifyV3Result.DecryptNotifyResult();
        WxPayRefundNotifyV3Result refundResult = new WxPayRefundNotifyV3Result();
        refundResult.setResult(decrypt);
        when(wxPayService.parseRefundNotifyV3Result(anyString(), any())).thenReturn(refundResult);
        when(wxpayHelper.wxRefundNotify(refundResult)).thenReturn("ok");

        String result = rest.publicWxpayRefundNotifyTenant(
            new MockHttpServletRequest(), "T001", "wx-app", "{}");

        assertEquals(WxPayNotifyResponse.fail("ok"), result);
        org.mockito.Mockito.verifyNoInteractions(payOrderService);
    }

}
