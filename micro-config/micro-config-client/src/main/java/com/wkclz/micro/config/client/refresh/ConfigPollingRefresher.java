package com.wkclz.micro.config.client.refresh;

import com.wkclz.micro.config.client.bean.constant.ConfigConstants;
import com.wkclz.micro.config.client.service.ConfigSnapshotReloader;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Description: 配置轮询兜底：单线程 daemon 调度，周期执行与事件触发相同的自拉刷新
 * （重拉快照 → diff 非空才刷 @Value），防事件信号丢失；间隔 micro-config.refresh-interval
 * （秒，默认 30，<=0 关闭），bean 销毁时关闭轮询线程
 * @author wangkaicun
 */
@Slf4j
@Component
public class ConfigPollingRefresher implements InitializingBean, DisposableBean {

    @Resource
    private ConfigRefreshListener listener;
    @Resource
    private ConfigSnapshotReloader reloader;
    @Resource
    private Environment environment;

    /**
     * 轮询调度器（关闭或间隔 <=0 时为 null）
     */
    private ScheduledExecutorService scheduler;

    @Override
    public void afterPropertiesSet() {
        double interval = resolveInterval();
        if (interval <= 0) {
            log.info("{} 轮询关闭: interval={}", ConfigConstants.LOG_PREFIX, interval);
            return;
        }
        long intervalMillis = (long) (interval * 1000);
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, ConfigConstants.POLLING_THREAD_NAME);
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleWithFixedDelay(this::poll, intervalMillis, intervalMillis, TimeUnit.MILLISECONDS);
        log.info("{} 轮询启动: interval={}s", ConfigConstants.LOG_PREFIX, interval);
    }

    @Override
    public void destroy() {
        if (scheduler == null) {
            return;
        }
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(3, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            scheduler.shutdownNow();
        }
        log.info("{} 轮询线程已关闭", ConfigConstants.LOG_PREFIX);
    }

    /**
     * 轮询任务：自拉刷新 diff 非空才刷注入点；reload 内部已容错，此处整体兜底保证不打断后续轮询（包内可见供测试）
     */
    void poll() {
        try {
            Set<String> keys = reloader.reload();
            if (!keys.isEmpty()) {
                listener.refresh(keys);
            }
        } catch (Exception e) {
            log.error("{} 轮询刷新异常，继续下一轮", ConfigConstants.LOG_PREFIX, e);
        }
    }

    /**
     * 轮询间隔（秒）：未配置按默认值，解析失败按默认值并告警
     */
    private double resolveInterval() {
        String raw = environment.getProperty(ConfigConstants.REFRESH_INTERVAL_KEY);
        if (raw == null || raw.isBlank()) {
            return ConfigConstants.REFRESH_INTERVAL_DEFAULT;
        }
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            log.warn("{} 轮询间隔配置非法: {}={}，按默认 {}s", ConfigConstants.LOG_PREFIX,
                ConfigConstants.REFRESH_INTERVAL_KEY, raw, ConfigConstants.REFRESH_INTERVAL_DEFAULT);
            return ConfigConstants.REFRESH_INTERVAL_DEFAULT;
        }
    }

}
