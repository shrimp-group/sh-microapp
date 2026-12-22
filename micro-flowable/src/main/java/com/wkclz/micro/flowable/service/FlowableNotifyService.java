package com.wkclz.micro.flowable.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.core.identity.IdentityContext;
import com.wkclz.flowable.client.bean.req.ProcInsIdsReq;
import com.wkclz.flowable.client.bean.resp.ActiveTaskResp;
import com.wkclz.flowable.client.bean.resp.InstanceActiveTaskResp;
import com.wkclz.flowable.client.config.FlowableClient;
import com.wkclz.micro.flowable.bean.dto.FlowableNotifyContext;
import com.wkclz.micro.flowable.bean.entity.FlowableNotifyRecord;
import com.wkclz.micro.flowable.bean.enums.ApplyStatus;
import com.wkclz.micro.flowable.bean.req.TaskUrgeReq;
import com.wkclz.micro.flowable.bean.resp.ApplyPageResp;
import com.wkclz.micro.flowable.config.FlowableNotifyProperties;
import com.wkclz.micro.flowable.mapper.FlowableNotifyRecordMapper;
import com.wkclz.micro.flowable.spi.FlowableNotifySpi;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 待办提醒与催办服务：待办提醒在发起/通过/驳回/转办/委派/加签动作成功后检测实例当前活动任务的审批人，
 * 经消息通知 SPI 发送提醒并落库（幂等去重、失败降级不阻断主流程）；
 * 催办由发起人主动触发（发起人校验 + 状态/活动任务校验 + 逐人频控 + 分组发送）
 */
@Slf4j
@Service
public class FlowableNotifyService {

    /** 待办提醒通知类型（幂等键组成，对应 flowable_notify_record.notify_type） */
    private static final String NOTIFY_TYPE_TODO = "TODO";

    /** 催办通知类型（频控键组成，对应 flowable_notify_record.notify_type） */
    private static final String NOTIFY_TYPE_URGE = "URGE";

    @Resource
    private FlowableNotifySpi notifySpi;
    @Resource
    private FlowableApplyService applyService;
    @Resource
    private FlowableClient flowableClient;
    @Resource
    private FlowableNotifyProperties notifyProperties;
    @Resource
    private FlowableNotifyRecordMapper notifyRecordMapper;

    /**
     * 检测流程实例当前活动任务的新待办并发送提醒：
     * 申请单经 JOIN 流程表查询（不存在跳过），活动任务中 assignee 非空的目标按 nodeKey 分组（同人同节点去重），
     * (procInsId, nodeKey, userCode, TODO) 幂等过滤后逐组调用 SPI，发送成功逐条落通知记录
     * （nodeKey 为空统一空串，MySQL 唯一索引对 NULL 不去重），唯一索引冲突兜底跳过。
     * 整个方法不抛异常，任何失败仅 log.error 降级，不影响发起/审批主流程
     */
    public void detectAndNotify(String procInsId) {
        if (procInsId == null || procInsId.isEmpty()) {
            return;
        }
        if (notifyProperties.getEnabled() == 0) {
            log.info("待办提醒未开启，跳过检测: procInsId={}", procInsId);
            return;
        }
        try {
            log.info("待办提醒检测开始: procInsId={}", procInsId);
            ApplyPageResp apply = applyService.selectByProcInsIdWithProcess(procInsId);
            if (apply == null) {
                log.info("待办提醒检测跳过，申请单不存在: procInsId={}", procInsId);
                return;
            }
            Map<String, Set<String>> nodeUsers = new LinkedHashMap<>();
            Map<String, String> nodeNames = new LinkedHashMap<>();
            collectAssignees(activeTasks(procInsId), nodeUsers, nodeNames);
            if (nodeUsers.isEmpty()) {
                log.info("待办提醒检测完成，无带审批人的活动任务: procInsId={}", procInsId);
                return;
            }
            Set<String> existingKeys = existingRecordKeys(procInsId, nodeUsers);
            int groups = 0;
            int users = 0;
            for (Map.Entry<String, Set<String>> entry : nodeUsers.entrySet()) {
                String nodeKey = entry.getKey();
                List<String> targets = entry.getValue().stream()
                        .filter(user -> !existingKeys.contains(nodeKey + "|" + user))
                        .toList();
                if (targets.isEmpty()) {
                    continue;
                }
                try {
                    notifySpi.onTodoCreated(buildContext(apply, nodeKey, nodeNames.get(nodeKey), targets));
                } catch (Exception e) {
                    log.error("待办提醒发送失败降级: procInsId={}, nodeKey={}, users={}", procInsId, nodeKey, targets.size(), e);
                    continue;
                }
                insertRecords(procInsId, nodeKey, targets);
                groups++;
                users += targets.size();
            }
            log.info("待办提醒检测完成: procInsId={}, groups={}, users={}", procInsId, groups, users);
        } catch (Exception e) {
            log.error("待办提醒检测失败降级: procInsId={}", procInsId, e);
        }
    }

    /**
     * 发起人对运行实例催办：校验总开关/申请单存在/运行中状态/发起人身份/活动任务非空，
     * 活动任务 assignee 目标按 nodeKey 分组，逐人按最近一次催办记录做频控
     * （间隔内跳过，全部被频控抛业务异常并提示最早可催办的剩余分钟，部分被频控仅催办其余人），
     * 分组调用 SPI onUrge（组级失败降级继续下一组），发送成功落 URGE 记录
     * （超间隔重复催办撞唯一索引转按 id 刷新通知时间，无可刷新记录时跳过），
     * 返回实际催办人数
     */
    public int urge(TaskUrgeReq req) {
        String procInsId = req.getProcInsId();
        log.info("流程催办: procInsId={}", procInsId);
        if (notifyProperties.getEnabled() == 0) {
            throw ValidationException.of("消息通知未开启，无法催办");
        }
        ApplyPageResp apply = applyService.selectByProcInsIdWithProcess(procInsId);
        if (apply == null) {
            throw ValidationException.of("流程申请单不存在");
        }
        if (!ApplyStatus.RUNNING.name().equals(apply.getStatus())) {
            throw ValidationException.of("流程已结束，无需催办");
        }
        if (!IdentityContext.getUserCode().equals(apply.getStartUserId())) {
            throw ValidationException.of("仅流程发起人可催办");
        }
        Map<String, Set<String>> nodeUsers = new LinkedHashMap<>();
        Map<String, String> nodeNames = new LinkedHashMap<>();
        collectAssignees(activeTasks(procInsId), nodeUsers, nodeNames);
        if (nodeUsers.isEmpty()) {
            throw ValidationException.of("流程已结束，无需催办");
        }
        List<String> targetUsers = nodeUsers.values().stream().flatMap(Set::stream).distinct().toList();
        LocalDateTime now = LocalDateTime.now();
        // 频控：逐人查最近一次催办记录，间隔内的人计入被频控；未频控记录留作冲突转更新复用
        Map<String, FlowableNotifyRecord> latestUrgeMap = new LinkedHashMap<>();
        Map<String, Long> rateLimited = new LinkedHashMap<>();
        for (String userCode : targetUsers) {
            FlowableNotifyRecord latest = notifyRecordMapper.selectLatestUrge(procInsId, userCode);
            latestUrgeMap.put(userCode, latest);
            Long remaining = remainingUrgeMinutes(latest, now);
            if (remaining != null) {
                rateLimited.put(userCode, remaining);
            }
        }
        if (rateLimited.keySet().containsAll(targetUsers)) {
            long minRemaining = rateLimited.values().stream().min(Long::compare).orElse(0L);
            throw ValidationException.of("催办过于频繁，请 {} 分钟后再试", minRemaining);
        }
        int groups = 0;
        int users = 0;
        for (Map.Entry<String, Set<String>> entry : nodeUsers.entrySet()) {
            String nodeKey = entry.getKey();
            List<String> targets = entry.getValue().stream()
                    .filter(user -> !rateLimited.containsKey(user))
                    .toList();
            if (targets.isEmpty()) {
                continue;
            }
            try {
                notifySpi.onUrge(buildContext(apply, nodeKey, nodeNames.get(nodeKey), targets));
            } catch (Exception e) {
                log.error("催办发送失败降级: procInsId={}, nodeKey={}, users={}", procInsId, nodeKey, targets.size(), e);
                continue;
            }
            upsertUrgeRecords(procInsId, nodeKey, targets, latestUrgeMap, now);
            groups++;
            users += targets.size();
        }
        log.info("流程催办完成: procInsId={}, groups={}, users={}, rateLimited={}",
                procInsId, groups, users, rateLimited.size());
        return users;
    }

    /** 催办频控剩余分钟：最近一次催办在配置间隔内返回剩余分钟（向上取整最小 1），无记录或已超间隔返回 null */
    private Long remainingUrgeMinutes(FlowableNotifyRecord latest, LocalDateTime now) {
        if (latest == null || latest.getNotifyTime() == null) {
            return null;
        }
        long intervalSeconds = notifyProperties.getUrgeIntervalMinutes() * 60L;
        long elapsedSeconds = Duration.between(latest.getNotifyTime(), now).getSeconds();
        if (elapsedSeconds >= intervalSeconds) {
            return null;
        }
        return Math.max(1, (intervalSeconds - elapsedSeconds + 59) / 60);
    }

    /** 逐条落催办记录（notify_type=URGE），唯一索引冲突（超间隔重复催办）转按 id 刷新通知时间重置频控窗口，无可刷新记录时跳过 */
    private void upsertUrgeRecords(String procInsId, String nodeKey, List<String> userCodes,
                                   Map<String, FlowableNotifyRecord> latestUrgeMap, LocalDateTime now) {
        for (String userCode : userCodes) {
            FlowableNotifyRecord record = new FlowableNotifyRecord();
            record.setNotifyType(NOTIFY_TYPE_URGE);
            record.setProcInsId(procInsId);
            record.setNodeKey(nodeKey);
            record.setUserCode(userCode);
            record.setNotifyTime(now);
            try {
                notifyRecordMapper.insert(record);
            } catch (DuplicateKeyException e) {
                FlowableNotifyRecord latest = latestUrgeMap.get(userCode);
                if (latest != null) {
                    notifyRecordMapper.updateNotifyTime(latest.getId(), now);
                    log.info("催办记录已存在，刷新通知时间: procInsId={}, nodeKey={}, userCode={}", procInsId, nodeKey, userCode);
                } else {
                    log.info("催办记录冲突且无可刷新记录，跳过: procInsId={}, nodeKey={}, userCode={}", procInsId, nodeKey, userCode);
                }
            }
        }
    }

    /** 收集活动任务中 assignee 非空的目标：按 nodeKey 分组同人去重，nodeKey/nodeName 为空统一空串 */
    private void collectAssignees(List<ActiveTaskResp> tasks, Map<String, Set<String>> nodeUsers, Map<String, String> nodeNames) {
        for (ActiveTaskResp task : tasks) {
            if (task == null || task.getAssignee() == null || task.getAssignee().isEmpty()) {
                continue;
            }
            String nodeKey = task.getTaskDefinitionKey() == null ? "" : task.getTaskDefinitionKey();
            nodeUsers.computeIfAbsent(nodeKey, k -> new LinkedHashSet<>()).add(task.getAssignee());
            nodeNames.putIfAbsent(nodeKey, task.getTaskName() == null ? "" : task.getTaskName());
        }
    }

    /** 实例当前活动任务明细，返回 data 为空时兜底空列表 */
    private List<ActiveTaskResp> activeTasks(String procInsId) {
        ProcInsIdsReq req = new ProcInsIdsReq();
        req.setProcessInstanceIds(List.of(procInsId));
        List<InstanceActiveTaskResp> assemblies = flowableClient.getTask().activeTaskList(req).getData();
        if (assemblies == null || assemblies.isEmpty()) {
            return List.of();
        }
        return assemblies.stream()
                .filter(a -> a != null && a.getTasks() != null)
                .flatMap(a -> a.getTasks().stream())
                .toList();
    }

    /** 已有 TODO 记录幂等键集合（nodeKey|userCode），nodeKey 统一空串口径 */
    private Set<String> existingRecordKeys(String procInsId, Map<String, Set<String>> nodeUsers) {
        List<String> userCodes = nodeUsers.values().stream().flatMap(Set::stream).distinct().toList();
        return notifyRecordMapper.selectByProcInsIdAndTypeAndUsers(procInsId, NOTIFY_TYPE_TODO, userCodes).stream()
                .map(r -> (r.getNodeKey() == null ? "" : r.getNodeKey()) + "|" + r.getUserCode())
                .collect(Collectors.toSet());
    }

    /** 组装通知上下文：业务字段取自申请单（JOIN 流程表回填流程名称），节点字段取自活动任务 */
    private FlowableNotifyContext buildContext(ApplyPageResp apply, String nodeKey, String nodeName, List<String> targets) {
        FlowableNotifyContext context = new FlowableNotifyContext();
        context.setApplyId(apply.getId());
        context.setApplyCode(apply.getApplyCode());
        context.setProcInsId(apply.getProcInsId());
        context.setProcessCode(apply.getDesignCode());
        context.setProcessName(apply.getDesignName());
        context.setBusinessType(apply.getBusinessType());
        context.setBusinessSummary(apply.getBusinessSummary());
        context.setStartUserId(apply.getStartUserId());
        context.setNodeKey(nodeKey);
        context.setNodeName(nodeName);
        context.setToUserCodes(targets);
        return context;
    }

    /** 逐条落通知记录（notify_type=TODO），唯一索引冲突（并发重复提醒）跳过该条 */
    private void insertRecords(String procInsId, String nodeKey, List<String> userCodes) {
        LocalDateTime now = LocalDateTime.now();
        for (String userCode : userCodes) {
            FlowableNotifyRecord record = new FlowableNotifyRecord();
            record.setNotifyType(NOTIFY_TYPE_TODO);
            record.setProcInsId(procInsId);
            record.setNodeKey(nodeKey);
            record.setUserCode(userCode);
            record.setNotifyTime(now);
            try {
                notifyRecordMapper.insert(record);
            } catch (DuplicateKeyException e) {
                log.info("待办提醒记录已存在，跳过: procInsId={}, nodeKey={}, userCode={}", procInsId, nodeKey, userCode);
            }
        }
    }
}
