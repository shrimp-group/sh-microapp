package com.wkclz.micro.dag.service;

import com.wkclz.micro.dag.bean.entity.DagExecutionLog;
import com.wkclz.micro.dag.bean.enums.ExecutionEvent;
import com.wkclz.micro.dag.mapper.DagExecutionLogMapper;
import com.wkclz.mybatis.service.BaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class DagExecutionLogService extends BaseService<DagExecutionLog, DagExecutionLogMapper> {

    /** 写入一条执行记录（CLAIM/SUCCESS/FAIL/... 全事件统一入口，logText 仅 NODE_LOG 使用） */
    public void log(String instanceCode, String nodeCode, Integer attempt,
                    ExecutionEvent event, String detailJson, String logText, String worker) {
        log.info("micro-dag: 执行记录 event={} instanceCode={} nodeCode={} attempt={}", event, instanceCode, nodeCode, attempt);
        insert(buildEntity(instanceCode, nodeCode, attempt, event, detailJson, logText, worker));
    }

    /** 批量写入执行记录（级联跳过/干预/回收/过程日志 flush 合并落库；空列表由 insertBatch 跳过） */
    public void logBatch(List<DagExecutionLog> entities) {
        log.info("micro-dag: 批量执行记录 size={}", entities == null ? 0 : entities.size());
        insertBatch(entities);
    }

    /** 构造执行记录实体（单条与批量共用，调用方收集后 logBatch） */
    public static DagExecutionLog buildEntity(String instanceCode, String nodeCode, Integer attempt,
                                              ExecutionEvent event, String detailJson, String logText, String worker) {
        DagExecutionLog entity = new DagExecutionLog();
        entity.setInstanceCode(instanceCode);
        entity.setNodeCode(nodeCode);
        entity.setAttempt(attempt);
        entity.setEvent(event.name());
        entity.setDetailJson(detailJson);
        entity.setLogText(logText);
        entity.setWorker(worker);
        return entity;
    }

    /** 6 参重载：无过程日志内容（logText 传 null） */
    public void log(String instanceCode, String nodeCode, Integer attempt,
                    ExecutionEvent event, String detailJson, String worker) {
        log(instanceCode, nodeCode, attempt, event, detailJson, null, worker);
    }

    /** 按节点查询执行记录（时间正序） */
    public List<DagExecutionLog> listByNode(String instanceCode, String nodeCode) {
        return mapper.listByNode(instanceCode, nodeCode);
    }

    /** 按实例查询执行记录（时间正序） */
    public List<DagExecutionLog> listByInstance(String instanceCode) {
        return mapper.listByInstanceCode(instanceCode);
    }
}
