package com.wkclz.micro.pay.rest;

import com.wkclz.core.base.R;
import com.wkclz.core.enums.EnvType;
import com.wkclz.micro.pay.bean.dto.PayOrderDto;
import com.wkclz.micro.pay.bean.entity.PayOrder;
import com.wkclz.micro.pay.bean.req.PayOrderMockPayReq;
import com.wkclz.micro.pay.bean.req.PayOrderReq;
import com.wkclz.micro.pay.bean.req.PayOrderStatusReq;
import com.wkclz.micro.pay.rest.custom.CustomPayOrderRest;
import com.wkclz.micro.pay.service.PayOrderService;
import com.wkclz.micro.pay.service.ShopOrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 用户端支付订单 REST 单元测试（Service 全部 mock）
 */
@ExtendWith(MockitoExtension.class)
class CustomPayOrderRestTest {

    @Mock
    private PayOrderService payOrderService;
    @Mock
    private ShopOrderService shopOrderService;

    @InjectMocks
    private CustomPayOrderRest rest;

    private PayOrderDto payOrderDto(String payStatus) {
        PayOrderDto dto = new PayOrderDto();
        dto.setOrderNo("O001");
        dto.setOutTradeNo("O001-1");
        dto.setPayStatus(payStatus);
        dto.setPayMethod("MOCK_PAY");
        dto.setPayFlowNo("flow-1");
        dto.setPayTime(java.time.LocalDateTime.of(2026, 1, 1, 12, 0));
        return dto;
    }

    @Test
    void shouldRejectMockPayInProd() {
        PayOrderMockPayReq req = new PayOrderMockPayReq();
        req.setPayMethod("MOCK_PAY");
        try (MockedStatic<com.wkclz.spring.config.Sys> sys = Mockito.mockStatic(com.wkclz.spring.config.Sys.class)) {
            sys.when(com.wkclz.spring.config.Sys::getCurrentEnv).thenReturn(EnvType.PROD);
            assertEquals(500, rest.commonPayorderPayMock(req).getCode());
        }
    }

    @Test
    void shouldRejectMockPayWhenMethodNotMock() {
        PayOrderMockPayReq req = new PayOrderMockPayReq();
        req.setPayMethod("WX_PAY");
        try (MockedStatic<com.wkclz.spring.config.Sys> ignored = Mockito.mockStatic(com.wkclz.spring.config.Sys.class)) {
            assertEquals(500, rest.commonPayorderPayMock(req).getCode());
        }
    }

    @Test
    void shouldMockPaySuccessfully() {
        PayOrderMockPayReq req = new PayOrderMockPayReq();
        req.setPayMethod("MOCK_PAY");
        when(shopOrderService.mockPayWithOrderInfo(req)).thenReturn(payOrderDto("PAID"));
        try (MockedStatic<com.wkclz.spring.config.Sys> ignored = Mockito.mockStatic(com.wkclz.spring.config.Sys.class)) {
            R<com.wkclz.micro.pay.bean.resp.PayOrderMockPayResp> result = rest.commonPayorderPayMock(req);
            assertEquals(200, result.getCode());
            assertEquals("PAID", result.getData().getPayStatus());
            assertEquals("O001-1", result.getData().getOutTradeNo());
            assertEquals("flow-1", result.getData().getPayFlowNo());
        }
    }

    @Test
    void shouldForwardPayRequest() {
        PayOrderReq req = new PayOrderReq();
        PayOrderDto dto = new PayOrderDto();
        dto.setOrderNo("O001");
        dto.setOutTradeNo("O001-1");
        dto.setPayStatus("PAYING");
        dto.setPayMethod("WX_PAY");
        dto.setAliPayBody("form");
        dto.setPrepayId("prepay");
        dto.setJsapiResult(java.util.Map.of("k", "v"));
        when(shopOrderService.payWithOrderInfo(any(), any(), any())).thenReturn(dto);

        R<com.wkclz.micro.pay.bean.resp.PayOrderPayResp> result =
            rest.commonPayorderPay(req, new MockHttpServletRequest(), new MockHttpServletResponse());

        assertEquals(200, result.getCode());
        assertEquals("form", result.getData().getAliPayBody());
        assertEquals("prepay", result.getData().getPrepayId());
        assertNotNull(result.getData().getJsapiResult());
    }

    @Test
    void shouldForwardStatusRequest() {
        PayOrderStatusReq req = new PayOrderStatusReq();
        req.setOrderNo("O001");
        PayOrder order = new PayOrder();
        order.setOrderNo("O001");
        order.setPayStatus("PAID");
        when(payOrderService.getPayOrderStatus2Custom(any())).thenReturn(order);

        R<com.wkclz.micro.pay.bean.resp.PayOrderStatusResp> result = rest.commonPayorderStatus(req);

        assertEquals(200, result.getCode());
        assertEquals("PAID", result.getData().getPayStatus());
    }

}
