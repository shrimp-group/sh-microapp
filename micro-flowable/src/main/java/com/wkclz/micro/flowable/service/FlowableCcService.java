package com.wkclz.micro.flowable.service;

import com.wkclz.flowable.client.bean.req.InstanceIdReq;
import com.wkclz.flowable.client.bean.resp.HistoryActivityResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.micro.flowable.bean.entity.FlowableApply;
import com.wkclz.micro.flowable.bean.entity.FlowableCcRecord;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.enums.NodeType;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 抄送检测与记录生成服务：发起/通过/驳回动作成功后检测实例当前停留的 CC 节点，
 * 复用审批人解析链解析抄送目标并落库（幂等去重、失败降级不阻断主流程）
 */
@Slf4j
@Service
public class FlowableCcService {

    @Resource
    private FlowableClient flowableClient;
    @Resource
    private FlowableApplyService applyService;
    @Resource
    private FlowableNodeConfigService nodeConfigService;
    @Resource
    private FlowableCcRecordService ccRecordService;

    /**
     * 检测流程实例当前未完成活动中的抄送（CC）节点并生成抄送记录：
     * 引擎无节点事件回调，采用业务侧动作后置检测——按活动 ID（即 BPMN nodeKey）匹配最新已发布版本的
     * CC 节点配置，复用审批人解析链解析目标（解析为空直接跳过，不套用空审批人策略；解析异常降级跳过该节点），
     * (procInsId, nodeKey, ccUser) 幂等去重后批量落库，唯一索引兜底并发冲突（冲突记录逐条跳过）。
     * 整个方法不抛异常，任何失败仅 log.error 降级，不影响审批/发起主流程
     */
    public void detectAndRecord(String procInsId) {
        if (procInsId == null || procInsId.isEmpty()) {
            return;
        }
        try {
            log.info("抄送检测开始: procInsId={}", procInsId);
            FlowableApply apply = applyService.selectByProcInsId(procInsId);
            if (apply == null) {
                log.info("抄送检测跳过，申请单不存在: procInsId={}", procInsId);
                return;
            }
            Map<String, FlowableNodeConfig> ccNodeMap = selectCcNodes(apply.getDesignCode());
            if (ccNodeMap.isEmpty()) {
                log.info("抄送检测跳过，无 CC 节点配置: processCode={}", apply.getDesignCode());
                return;
            }
            List<HistoryActivityResp> activities = historyActivityList(procInsId);
            // 未完成活动（endTime 为空）即实例当前停留节点
            Set<String> activeNodeKeys = activities.stream()
                    .filter(a -> a.getEndTime() == null)
                    .map(HistoryActivityResp::getActivityId)
                    .collect(Collectors.toSet());
            List<FlowableNodeConfig> hitNodes = ccNodeMap.values().stream()
                    .filter(n -> activeNodeKeys.contains(n.getNodeKey()))
                    .toList();
            if (hitNodes.isEmpty()) {
                log.info("抄送检测完成，无停留中的 CC 节点: procInsId={}, activeNodes={}", procInsId, activeNodeKeys.size());
                return;
            }
            Set<String> existingKeys = existingRecordKeys(procInsId, hitNodes);
            List<FlowableCcRecord> records = resolveRecords(apply, hitNodes, existingKeys);
            if (records.isEmpty()) {
                log.info("抄送检测完成，无新增记录: procInsId={}", procInsId);
                return;
            }
            insertRecords(records);
            log.info("抄送检测完成，生成抄送记录: procInsId={}, rows={}", procInsId, records.size());
        } catch (Exception e) {
            log.error("抄送检测失败降级: procInsId={}", procInsId, e);
        }
    }

    /** 按流程编码查询最新已发布版本节点配置并取 CC 节点（nodeKey → 配置），运行态回填沿用模块"最新已发布版本"约定 */
    private Map<String, FlowableNodeConfig> selectCcNodes(String processCode) {
        return nodeConfigService.selectLatestPublishedByProcessCodes(List.of(processCode)).stream()
                .filter(n -> NodeType.CC.name().equals(n.getNodeType()) && n.getNodeKey() != null)
                .collect(Collectors.toMap(FlowableNodeConfig::getNodeKey, n -> n, (a, b) -> a));
    }

    /** 引擎历史活动列表，返回 data 为空时兜底空列表 */
    private List<HistoryActivityResp> historyActivityList(String procInsId) {
        InstanceIdReq req = new InstanceIdReq();
        req.setProcessInstanceId(procInsId);
        List<HistoryActivityResp> activities = flowableClient.getHistory().activityList(req).getData();
        return activities == null ? List.of() : activities;
    }

    /** 已有记录幂等键集合（nodeKey|ccUser） */
    private Set<String> existingRecordKeys(String procInsId, List<FlowableNodeConfig> hitNodes) {
        List<String> nodeKeys = hitNodes.stream().map(FlowableNodeConfig::getNodeKey).distinct().toList();
        return ccRecordService.selectByProcInsIdAndNodeKeys(procInsId, nodeKeys).stream()
                .map(r -> r.getNodeKey() + "|" + r.getCcUser())
                .collect(Collectors.toSet());
    }

    /**
     * 组装待落库记录：逐节点解析抄送目标（复用审批人解析链），空目标跳过不套用空审批人策略，
     * 解析异常仅记日志降级跳过该节点，批内 (nodeKey|ccUser) 二次去重
     */
    private List<FlowableCcRecord> resolveRecords(FlowableApply apply, List<FlowableNodeConfig> hitNodes, Set<String> existingKeys) {
        // 节点配置按最新已发布版本挂载，同批次行版本一致，取首个行版本落库
        Integer processVersion = hitNodes.getFirst().getProcessVersion();
        List<FlowableCcRecord> records = new ArrayList<>();
        for (FlowableNodeConfig node : hitNodes) {
            List<String> targets;
            try {
                targets = nodeConfigService.resolveAssignees(node, apply.getDesignCode(), apply.getStartUserId());
            } catch (Exception e) {
                log.error("抄送目标解析失败，降级跳过该节点: procInsId={}, nodeKey={}", apply.getProcInsId(), node.getNodeKey(), e);
                continue;
            }
            if (targets == null || targets.isEmpty()) {
                log.info("抄送目标为空，跳过: procInsId={}, nodeKey={}", apply.getProcInsId(), node.getNodeKey());
                continue;
            }
            for (String ccUser : targets) {
                if (ccUser == null || ccUser.isEmpty()) {
                    continue;
                }
                String key = node.getNodeKey() + "|" + ccUser;
                if (!existingKeys.add(key)) {
                    continue;
                }
                records.add(buildRecord(apply, processVersion, node, ccUser));
            }
        }
        return records;
    }

    private FlowableCcRecord buildRecord(FlowableApply apply, Integer processVersion, FlowableNodeConfig node, String ccUser) {
        FlowableCcRecord record = new FlowableCcRecord();
        record.setCcUser(ccUser);
        record.setProcInsId(apply.getProcInsId());
        record.setProcDefId(apply.getProcDefId());
        record.setApplyId(apply.getId());
        record.setProcessCode(apply.getDesignCode());
        record.setProcessVersion(processVersion);
        record.setNodeKey(node.getNodeKey());
        record.setNodeName(node.getNodeName());
        record.setReadFlag(0);
        return record;
    }

    /** 批量落库，唯一索引冲突兜底：转逐条写入并跳过已存在记录（驳回重走并发场景） */
    private void insertRecords(List<FlowableCcRecord> records) {
        try {
            ccRecordService.insertBatch(records);
        } catch (DuplicateKeyException e) {
            log.info("抄送记录批量写入冲突，转逐条写入: rows={}", records.size());
            for (FlowableCcRecord record : records) {
                try {
                    ccRecordService.insert(record);
                } catch (DuplicateKeyException dup) {
                    log.info("抄送记录已存在，跳过: procInsId={}, nodeKey={}, ccUser={}",
                            record.getProcInsId(), record.getNodeKey(), record.getCcUser());
                }
            }
        }
    }
}
