package com.wkclz.micro.config.client.event;

/**
 * Description: 配置刷新信号事件（普通 POJO，进程内广播），仅表示"配置已变更"，不携带变更 keys；
 * 变更 key 由 client 监听后自行查库全量重拉快照并 diff 新旧快照得出
 * @author wangkaicun
 */
public class ConfigRefreshEvent {

}
