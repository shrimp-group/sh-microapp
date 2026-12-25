package com.wkclz.micro.dag.cache;

import com.wkclz.micro.dag.bean.constant.DagChannel;
import com.wkclz.micro.dag.bean.constant.DagConstants;
import com.wkclz.micro.dag.config.DagProperties;
import com.wkclz.micro.dag.scheduler.DagTriggerScheduler;
import com.wkclz.micro.dag.service.DagProcessVersionService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

/**
 * 触发器刷新监听：定义发布事件广播 → 本机重建该流程触发状态（channel=db 不启用，由兜底校对兜底）
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "dag", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DagTriggerRefreshListener implements MessageListener {

    @Resource
    private DagProperties properties;
    @Resource
    private DagProcessVersionService versionService;
    @Resource
    private DagTriggerScheduler triggerScheduler;
    @Resource
    private RedisMessageListenerContainer redisMessageListenerContainer;

    @PostConstruct
    public void init() {
        if (DagConstants.CHANNEL_DB.equalsIgnoreCase(properties.getChannel())) {
            log.info("micro-dag: dag.channel=db，触发器刷新监听未启用");
            return;
        }
        redisMessageListenerContainer.addMessageListener(this, ChannelTopic.of(DagChannel.TRIGGER_REFRESH));
        log.info("micro-dag: 触发器刷新监听已注册");
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String dagCode = message == null || message.getBody() == null ? "" : new String(message.getBody());
        log.info("micro-dag: 收到触发刷新广播 dagCode={}", dagCode);
        // 广播同步失效本机定义缓存（空 dagCode 全量重建场景清空全部）
        versionService.evictDefCache(dagCode);
        triggerScheduler.refresh(dagCode);
    }
}
