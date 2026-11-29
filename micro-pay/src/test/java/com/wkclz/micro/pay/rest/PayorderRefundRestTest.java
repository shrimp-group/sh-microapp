package com.wkclz.micro.pay.rest;

import com.wkclz.core.base.R;
import com.wkclz.micro.pay.bean.req.PayOrderRefundReq;
import com.wkclz.micro.pay.rest.manager.PayorderRefundRest;
import com.wkclz.micro.pay.service.ShopOrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 退款管理 REST 单元测试（Service mock，验证转发）
 */
@ExtendWith(MockitoExtension.class)
class PayorderRefundRestTest {

    @Mock
    private ShopOrderService shopOrderService;

    @InjectMocks
    private PayorderRefundRest rest;

    @Test
    void shouldForwardRefundRequestWithDefaultReason() {
        PayOrderRefundReq req = new PayOrderRefundReq();
        req.setOrderNo("O001");
        req.setRefundAmount(BigDecimal.TEN);
        req.setRefundNo("R1");
        req.setSubOrderNo("S001");
        when(shopOrderService.managerPayRefund(any(), any(), any(), any(), any())).thenReturn("done");

        R<String> result = rest.refund(req);

        assertEquals(200, result.getCode());
        assertEquals("done", result.getData());
        verify(shopOrderService).managerPayRefund(any(), any(), any(), org.mockito.ArgumentMatchers.eq("商家退款"), any());
    }

    @Test
    void shouldForwardRefundRequestWithGivenReason() {
        PayOrderRefundReq req = new PayOrderRefundReq();
        req.setOrderNo("O001");
        req.setReason("custom reason");
        when(shopOrderService.managerPayRefund(any(), any(), any(), any(), any())).thenReturn("done");

        R<String> result = rest.refund(req);

        assertEquals(200, result.getCode());
        verify(shopOrderService).managerPayRefund(any(), any(), any(), org.mockito.ArgumentMatchers.eq("custom reason"), any());
    }

}
