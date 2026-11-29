package com.wkclz.micro.pay;

import com.wkclz.micro.pay.bean.dto.OrderInfoForPay;
import com.wkclz.micro.pay.bean.dto.OrderPayResult;
import com.wkclz.micro.pay.bean.dto.PayAlipayConfigDto;
import com.wkclz.micro.pay.bean.dto.PayOrderDto;
import com.wkclz.micro.pay.bean.dto.PayWxpayConfigDto;
import com.wkclz.micro.pay.bean.entity.PayAlipayConfig;
import com.wkclz.micro.pay.bean.entity.PayOrder;
import com.wkclz.micro.pay.bean.entity.PayWxpayConfig;
import com.wkclz.micro.pay.bean.enums.PayMethod;
import com.wkclz.micro.pay.bean.enums.PayStatus;
import com.wkclz.micro.pay.bean.enums.TerminalType;
import com.wkclz.micro.pay.bean.req.AlipayConfigCreateReq;
import com.wkclz.micro.pay.bean.req.AlipayConfigInfoReq;
import com.wkclz.micro.pay.bean.req.AlipayConfigPageReq;
import com.wkclz.micro.pay.bean.req.AlipayConfigRemoveReq;
import com.wkclz.micro.pay.bean.req.AlipayConfigUpdateReq;
import com.wkclz.micro.pay.bean.req.PayOrderCreateReq;
import com.wkclz.micro.pay.bean.req.PayOrderMockPayReq;
import com.wkclz.micro.pay.bean.req.PayOrderRefundReq;
import com.wkclz.micro.pay.bean.req.PayOrderReq;
import com.wkclz.micro.pay.bean.req.PayOrderStatusReq;
import com.wkclz.micro.pay.bean.req.WxpayConfigCreateReq;
import com.wkclz.micro.pay.bean.req.WxpayConfigInfoReq;
import com.wkclz.micro.pay.bean.req.WxpayConfigPageReq;
import com.wkclz.micro.pay.bean.req.WxpayConfigRemoveReq;
import com.wkclz.micro.pay.bean.req.WxpayConfigUpdateReq;
import com.wkclz.micro.pay.bean.resp.AlipayConfigCreateResp;
import com.wkclz.micro.pay.bean.resp.AlipayConfigInfoResp;
import com.wkclz.micro.pay.bean.resp.AlipayConfigPageResp;
import com.wkclz.micro.pay.bean.resp.AlipayConfigUpdateResp;
import com.wkclz.micro.pay.bean.resp.PayOrderMockPayResp;
import com.wkclz.micro.pay.bean.resp.PayOrderPayResp;
import com.wkclz.micro.pay.bean.resp.PayOrderStatusResp;
import com.wkclz.micro.pay.bean.resp.WxpayConfigCreateResp;
import com.wkclz.micro.pay.bean.resp.WxpayConfigInfoResp;
import com.wkclz.micro.pay.bean.resp.WxpayConfigPageResp;
import com.wkclz.micro.pay.bean.resp.WxpayConfigUpdateResp;
import com.wkclz.micro.pay.bean.vo.AlipayNotify;
import com.wkclz.micro.testsupport.CopyCoverageTestSupport;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * bean 包全量拷贝方法与构造器覆盖测试。
 */
class BeanCopyCoverageTest {

    /**
     * bean 包下全部类：有手写 copy 方法的类逐一断言，无 copy 方法的类在构造器覆盖用例中实例化。
     */
    private static List<Class<?>> allBeanClasses() {
        return List.of(
            // entity
            PayAlipayConfig.class, PayOrder.class, PayWxpayConfig.class,
            // dto
            PayAlipayConfigDto.class, PayWxpayConfigDto.class, PayOrderDto.class,
            OrderInfoForPay.class, OrderPayResult.class,
            // enums
            PayMethod.class, PayStatus.class, TerminalType.class,
            // req
            AlipayConfigCreateReq.class, AlipayConfigInfoReq.class, AlipayConfigPageReq.class,
            AlipayConfigRemoveReq.class, AlipayConfigUpdateReq.class,
            PayOrderCreateReq.class, PayOrderMockPayReq.class, PayOrderRefundReq.class,
            PayOrderReq.class, PayOrderStatusReq.class,
            WxpayConfigCreateReq.class, WxpayConfigInfoReq.class, WxpayConfigPageReq.class,
            WxpayConfigRemoveReq.class, WxpayConfigUpdateReq.class,
            // resp
            AlipayConfigCreateResp.class, AlipayConfigInfoResp.class, AlipayConfigPageResp.class,
            AlipayConfigUpdateResp.class, PayOrderMockPayResp.class, PayOrderPayResp.class,
            PayOrderStatusResp.class, WxpayConfigCreateResp.class, WxpayConfigInfoResp.class,
            WxpayConfigPageResp.class, WxpayConfigUpdateResp.class,
            // vo
            AlipayNotify.class
        );
    }

    @Test
    void shouldCoverAllCopyMethods() {
        CopyCoverageTestSupport.coverAll(allBeanClasses());
    }

    @Test
    void shouldInstantiateAllBeanClasses() throws Exception {
        for (Class<?> type : allBeanClasses()) {
            // 枚举由编译器生成带参构造器，跳过实例化（枚举值已在 enum 用例中覆盖）
            if (type.isEnum()) {
                continue;
            }
            Constructor<?> ctor = type.getDeclaredConstructor();
            ctor.setAccessible(true);
            assertNotNull(ctor.newInstance(), type.getSimpleName() + " should be instantiable");
        }
    }

    @Test
    void shouldCopyConfigDtoFromEntity() {
        PayAlipayConfig entity = new PayAlipayConfig();
        entity.setAppId("app-1");
        PayAlipayConfigDto dto = PayAlipayConfigDto.copy(entity);
        assertEquals("app-1", dto.getAppId());

        PayWxpayConfig wxEntity = new PayWxpayConfig();
        wxEntity.setAppId("wx-1");
        PayWxpayConfigDto wxDto = PayWxpayConfigDto.copy(wxEntity);
        assertEquals("wx-1", wxDto.getAppId());
    }

    @Test
    void shouldExposeEnumDescriptions() {
        assertEquals("支付宝", PayMethod.ALI_PAY.getValue());
        assertEquals("微信", PayMethod.WX_PAY.getValue());
        assertEquals("银联", PayMethod.UNION_PAY.getValue());
        assertEquals("模拟支付", PayMethod.MOCK_PAY.getValue());

        assertEquals("新建", PayStatus.NEW.getValue());
        assertEquals("支付中", PayStatus.PAYING.getValue());
        assertEquals("支付失败", PayStatus.PAYERROR.getValue());
        assertEquals("订单不存在", PayStatus.ORDERNOTEXIST.getValue());
        assertEquals("订单已关闭", PayStatus.CLOSED.getValue());
        assertEquals("支付取消", PayStatus.CANCEL.getValue());
        assertEquals("已支付", PayStatus.PAID.getValue());
        assertEquals("退款中", PayStatus.REFUNDING.getValue());
        assertEquals("已退款", PayStatus.REFUNDED.getValue());
        assertEquals("已完成", PayStatus.FINISHED.getValue());

        assertEquals("PC", TerminalType.PC.getValue());
        assertEquals("H5", TerminalType.H5.getValue());
        assertEquals("应用", TerminalType.APP.getValue());
        assertEquals("微信", TerminalType.WX.getValue());
        assertEquals("小程序", TerminalType.MINIAPP.getValue());
    }

}
