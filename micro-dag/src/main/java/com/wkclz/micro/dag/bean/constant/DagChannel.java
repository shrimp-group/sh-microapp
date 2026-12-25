package com.wkclz.micro.dag.bean.constant;

/**
 * Redis Pub/Sub 频道常量（仅加速通道，DB 为事实源）
 */
public final class DagChannel {

    /** 中断广播，payload = instanceCode:nodeCode */
    public static final String INTERRUPT = "sh:micro:dag:interrupt";

    /** 调度唤醒广播，payload = 时间戳 */
    public static final String WAKEUP = "sh:micro:dag:wakeup";

    /** 触发器刷新广播（定义发布事件），payload = dagCode（空为全量重建） */
    public static final String TRIGGER_REFRESH = "sh:micro:dag:trigger-refresh";

    private DagChannel() {
    }
}
