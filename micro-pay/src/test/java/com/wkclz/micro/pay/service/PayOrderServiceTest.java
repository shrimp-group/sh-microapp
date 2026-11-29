package com.wkclz.micro.pay.service;

import com.wkclz.core.enums.ResultCode;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.micro.pay.bean.entity.PayOrder;
import com.wkclz.micro.pay.mapper.PayOrderMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.BeforeEach;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 支付订单单表服务单元测试（纯 Mockito，不依赖 Spring 上下文）
 */
@ExtendWith(MockitoExtension.class)
class PayOrderServiceTest {

    @Mock
    private PayOrderMapper mapper;

    @InjectMocks
    private PayOrderService payOrderService;

    @BeforeEach
    void injectMapper() {
        // BaseService 泛型字段无法被 @InjectMocks 注入，手动注入
        org.springframework.test.util.ReflectionTestUtils.setField(payOrderService, "mapper", mapper);
    }

    private PayOrder order() {
        PayOrder order = new PayOrder();
        order.setId(1L);
        order.setOrderNo("O001");
        order.setOutTradeNo("O001");
        order.setUserCode("U001");
        return order;
    }

    @Test
    void shouldReturnActivePayOrders() {
        PayOrder param = new PayOrder();
        when(mapper.getActivePayOrder(param)).thenReturn(List.of(order()));

        List<PayOrder> result = payOrderService.getActivePayOrder(param);

        assertEquals(1, result.size());
        verify(mapper).getActivePayOrder(param);
    }

    @Test
    void shouldReturnOrderStatusWithCurrentUser() {
        PayOrder param = new PayOrder();
        when(mapper.getOrderStatus(any())).thenReturn(order());

        try (MockedStatic<IdentityContext> ignored = Mockito.mockStatic(IdentityContext.class)) {
            Mockito.when(IdentityContext.getUserCode()).thenReturn("U001");
            PayOrder result = payOrderService.getPayOrderStatus2Custom(param);
            assertNotNull(result);
            assertEquals("U001", param.getUserCode());
        }
    }

    @Test
    void shouldRejectWhenOrderStatusNotFound() {
        PayOrder param = new PayOrder();
        when(mapper.getOrderStatus(any())).thenReturn(null);

        try (MockedStatic<IdentityContext> ignored = Mockito.mockStatic(IdentityContext.class)) {
            Mockito.when(IdentityContext.getUserCode()).thenReturn("U001");
            ValidationException ex = assertThrows(ValidationException.class,
                () -> payOrderService.getPayOrderStatus2Custom(param));
            assertEquals("您无权查看此订单信息!", ex.getMessage());
        }
    }

    @Test
    void shouldRejectBlankOutTradeNo() {
        ValidationException ex = assertThrows(ValidationException.class,
            () -> payOrderService.getPayOrderByOutTradeNo(" "));
        assertEquals("outTradeNo 不能为空", ex.getMessage());
    }

    @Test
    void shouldReturnOrderByOutTradeNo() {
        when(mapper.getPayOrderByOutTradeNo("O001")).thenReturn(order());

        PayOrder result = payOrderService.getPayOrderByOutTradeNo("O001");

        assertNotNull(result);
        verify(mapper).getPayOrderByOutTradeNo("O001");
    }

    @Test
    void shouldInsertOnCreate() {
        PayOrder entity = order();
        when(mapper.insert(entity)).thenReturn(1);

        PayOrder result = payOrderService.create(entity);

        assertSame(entity, result);
        verify(mapper).insert(entity);
    }

    @Test
    void shouldRejectUpdateWhenOrderNotExist() {
        PayOrder entity = order();
        when(mapper.selectById(1L)).thenReturn(null);

        ValidationException ex = assertThrows(ValidationException.class, () -> payOrderService.update(entity));
        assertEquals(ResultCode.RECORD_NOT_EXIST.getMessage(), ex.getMessage());
    }

    @Test
    void shouldMergeAndUpdateOnUpdate() {
        PayOrder oldOrder = order();
        oldOrder.setPayStatus("PAYING");

        PayOrder entity = new PayOrder();
        entity.setId(1L);
        entity.setPayStatus("PAID");

        when(mapper.selectById(1L)).thenReturn(oldOrder);

        PayOrder result = payOrderService.update(entity);

        assertEquals("PAID", result.getPayStatus());
        assertEquals("O001", result.getOrderNo());
        verify(mapper).updateByIdSelective(oldOrder);
    }

}
