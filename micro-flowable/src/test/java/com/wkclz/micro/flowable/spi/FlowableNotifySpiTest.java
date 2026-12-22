package com.wkclz.micro.flowable.spi;

import com.wkclz.micro.flowable.bean.dto.FlowableNotifyContext;
import org.junit.jupiter.api.Test;

/**
 * 消息通知 SPI default 方法覆盖测试：业务系统未实现回调点时走 default 空实现，可安全调用（no-op）
 */
class FlowableNotifySpiTest {

    @Test
    void defaultMethodsShouldBeNoOp() {
        FlowableNotifySpi spi = new FlowableNotifySpi() {
        };
        spi.onTodoCreated(new FlowableNotifyContext());
        spi.onUrge(new FlowableNotifyContext());
    }
}
