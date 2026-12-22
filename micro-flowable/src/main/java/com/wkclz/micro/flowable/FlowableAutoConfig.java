package com.wkclz.micro.flowable;

import com.wkclz.micro.flowable.api.FlowableMsgNotifySpi;
import com.wkclz.micro.flowable.spi.FlowableNotifySpi;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@MapperScan({"com.wkclz.micro.flowable.mapper"})
@ComponentScan(basePackages = {"com.wkclz.micro.flowable"})
public class FlowableAutoConfig {

    /** 消息通知默认实现（消息中心站内信）：业务系统注册自定义 FlowableNotifySpi Bean 时自动退位 */
    @Bean
    @ConditionalOnMissingBean(FlowableNotifySpi.class)
    public FlowableMsgNotifySpi flowableMsgNotifySpi() {
        return new FlowableMsgNotifySpi();
    }
}
