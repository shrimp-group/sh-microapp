package com.wkclz.micro.flowable.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wkclz.core.base.BaseEntity;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.enums.NodeType;
import com.wkclz.micro.flowable.mapper.FlowableNodeConfigMapper;
import com.wkclz.mybatis.service.BaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class FlowableNodeConfigService extends BaseService<FlowableNodeConfig, FlowableNodeConfigMapper> {

    /** 网关出边条件 JSON 序列化（条件表达式含引号等字符，禁止手工拼接） */
    private static final ObjectMapper CONDITION_JSON_MAPPER = new ObjectMapper();

    /**
     * 解析 BPMN XML 并与存量节点配置差量同步：按 nodeKey 对比，新增缺失节点、
     * 删除多余节点、更新名称/类型/顺序/网关条件变更的节点（保留人工审批配置 assigneeType/assigneeValue/formFields）。
     * 事务内执行 insertBatch + updateByIdSelective + deleteByIds（同 micro-dict 差量同步模式）。
     * 使用 Flowable BPMN Model API（flowable-bpmn-model 由 sh-flowable-client 传递依赖引入）。
     * 若解析失败仅记录日志，不阻塞设计保存。
     */
    public void syncFromXml(String designCode, String xmlContent) {
        List<FlowableNodeConfig> parsedNodes;
        try {
            parsedNodes = parseNodes(xmlContent);
        } catch (Exception e) {
            log.warn("解析 BPMN XML 失败，跳过节点差量同步: designCode={}", designCode, e);
            return;
        }
        log.info("节点配置差量同步开始: designCode={}, xmlNodes={}", designCode, parsedNodes.size());

        List<FlowableNodeConfig> oldRows = selectByDesignCode(designCode);
        Map<String, FlowableNodeConfig> oldMap = oldRows.stream()
                .filter(n -> n.getNodeKey() != null)
                .collect(Collectors.toMap(FlowableNodeConfig::getNodeKey, n -> n, (a, b) -> a));

        List<FlowableNodeConfig> inserts = new ArrayList<>();
        List<FlowableNodeConfig> updates = new ArrayList<>();
        Set<String> parsedKeys = new HashSet<>();
        for (FlowableNodeConfig parsed : parsedNodes) {
            parsedKeys.add(parsed.getNodeKey());
            FlowableNodeConfig old = oldMap.get(parsed.getNodeKey());
            if (old == null) {
                parsed.setDesignCode(designCode);
                // insertBatch 空值也显式插入，NOT NULL 列 sort 需给定默认值
                parsed.setSort(0);
                inserts.add(parsed);
                continue;
            }
            boolean changed = false;
            if (!Objects.equals(parsed.getNodeName(), old.getNodeName())) {
                old.setNodeName(parsed.getNodeName());
                changed = true;
            }
            if (!Objects.equals(parsed.getNodeType(), old.getNodeType())) {
                old.setNodeType(parsed.getNodeType());
                changed = true;
            }
            if (!Objects.equals(parsed.getOrderNum(), old.getOrderNum())) {
                old.setOrderNum(parsed.getOrderNum());
                changed = true;
            }
            if (isConditionChanged(parsed, old)) {
                // 条件表达式随 XML 更新（非人工配置字段）；updateByIdSelective 不写 null，清除时以空串落库
                old.setConditionExpr(parsed.getConditionExpr() != null
                        ? parsed.getConditionExpr() : FlowableConstants.EMPTY_CONDITION_EXPR);
                changed = true;
            }
            if (changed) {
                updates.add(old);
            }
        }
        // 保留：nodeKey 命中本次解析的存量行；其余（nodeKey 为 null 或重复的脏行）一并清理
        Set<Long> retainIds = oldMap.values().stream()
                .filter(n -> parsedKeys.contains(n.getNodeKey()))
                .map(BaseEntity::getId)
                .collect(Collectors.toSet());
        List<Long> deleteIds = oldRows.stream()
                .map(BaseEntity::getId)
                .filter(id -> !retainIds.contains(id))
                .toList();

        if (!inserts.isEmpty()) {
            insertBatch(inserts);
        }
        for (FlowableNodeConfig update : updates) {
            updateByIdSelective(update);
        }
        deleteByIdList(deleteIds);
        log.info("节点配置差量同步完成: designCode={}, 新增={}, 更新={}, 删除={}", designCode, inserts.size(), updates.size(), deleteIds.size());
    }

    /**
     * 网关条件是否变化：双侧空白（null/空串）视为"无条件"相等，仅在有效条件增删改时判定变更，
     * 避免对非网关节点与无条件网关产生无谓更新行
     */
    private boolean isConditionChanged(FlowableNodeConfig parsed, FlowableNodeConfig old) {
        String parsedCond = isBlank(parsed.getConditionExpr()) ? null : parsed.getConditionExpr();
        String oldCond = isBlank(old.getConditionExpr()) ? null : old.getConditionExpr();
        return !Objects.equals(parsedCond, oldCond);
    }

    private boolean isBlank(String value) {
        return value == null || value.isEmpty();
    }

    public void deleteByDesignCode(String designCode) {
        log.info("删除设计全部节点配置: designCode={}", designCode);
        List<Long> ids = selectByDesignCode(designCode).stream()
                .map(BaseEntity::getId)
                .toList();
        deleteByIdList(ids);
    }

    /** 按主键批量删除节点配置，空列表不执行删除 */
    private void deleteByIdList(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        FlowableNodeConfig delParam = new FlowableNodeConfig();
        delParam.setIds(ids);
        deleteByIds(delParam);
    }

    public List<FlowableNodeConfig> selectByDesignCode(String designCode) {
        FlowableNodeConfig param = new FlowableNodeConfig();
        param.setDesignCode(designCode);
        return selectByEntity(param);
    }

    /** 自定义 SQL：按 sort, id 升序 */
    public List<FlowableNodeConfig> getNodeConfigList(FlowableNodeConfig entity) {
        return mapper.getNodeConfigList(entity);
    }

    // 按设计编码批量查询节点配置，入参为空返回空列表
    public List<FlowableNodeConfig> selectByDesignCodes(Collection<String> designCodes) {
        if (designCodes == null || designCodes.isEmpty()) {
            return Collections.emptyList();
        }
        return mapper.selectByDesignCodes(designCodes);
    }

    /** 按 designCode 分组节点配置（designCode 为空的节点跳过），供任务/申请列表回填审批人时复用 */
    public Map<String, List<FlowableNodeConfig>> groupByDesignCode(Collection<String> designCodes) {
        Map<String, List<FlowableNodeConfig>> nodeMap = new HashMap<>();
        for (FlowableNodeConfig node : selectByDesignCodes(designCodes)) {
            if (node.getDesignCode() == null) {
                continue;
            }
            nodeMap.computeIfAbsent(node.getDesignCode(), k -> new ArrayList<>()).add(node);
        }
        return nodeMap;
    }

    /**
     * 处理人展示文本纯计算重载，节点配置由调用方批量查询后传入：
     * 引擎受理人优先；USER/ROLE/DEPT 取节点配置值，STARTER 取发起人，nodeKey 缺失/配置缺失/类型未知时 '-'
     */
    public String calcAssigneeText(String nodeKey, String assignee, String startUserId, List<FlowableNodeConfig> nodes) {
        if (assignee != null && !assignee.isEmpty()) {
            return assignee;
        }
        if (nodeKey == null || nodeKey.isEmpty() || nodes == null || nodes.isEmpty()) {
            return FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER;
        }
        FlowableNodeConfig node = nodes.stream()
                .filter(n -> nodeKey.equals(n.getNodeKey())).findFirst().orElse(null);
        if (node == null || node.getAssigneeType() == null || node.getAssigneeType().isEmpty()) {
            return FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER;
        }
        switch (node.getAssigneeType()) {
            case FlowableConstants.ASSIGNEE_TYPE_USER:
            case FlowableConstants.ASSIGNEE_TYPE_ROLE:
            case FlowableConstants.ASSIGNEE_TYPE_DEPT:
                return node.getAssigneeValue() != null && !node.getAssigneeValue().isEmpty()
                        ? node.getAssigneeValue() : FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER;
            case FlowableConstants.ASSIGNEE_TYPE_STARTER:
                return startUserId != null ? startUserId : FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER;
            default:
                return FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER;
        }
    }

    /**
     * 解析 BPMN XML 为节点行：连线（sequenceFlow）不生成节点行；
     * 网关行承载其全部出边条件 JSON（flowId → conditionExpression，按 XML 文档顺序），无条件的网关为 null
     */
    private List<FlowableNodeConfig> parseNodes(String xmlContent) {
        org.flowable.bpmn.model.BpmnModel model = new org.flowable.bpmn.converter.BpmnXMLConverter()
                .convertToBpmnModel(
                        () -> new ByteArrayInputStream(xmlContent.getBytes(StandardCharsets.UTF_8)),
                        false, false);
        List<FlowableNodeConfig> nodes = new ArrayList<>();
        int order = 0;
        for (org.flowable.bpmn.model.Process process : model.getProcesses()) {
            // 先收集网关出边条件：sourceRef(网关 id) → (出边 id → 条件表达式，保留 XML 文档顺序)
            Map<String, Map<String, String>> gatewayConditions = new HashMap<>();
            for (org.flowable.bpmn.model.FlowElement element : process.getFlowElements()) {
                if (element instanceof org.flowable.bpmn.model.SequenceFlow flow
                        && flow.getConditionExpression() != null && !flow.getConditionExpression().isEmpty()) {
                    gatewayConditions.computeIfAbsent(flow.getSourceRef(), k -> new LinkedHashMap<>())
                            .put(flow.getId(), flow.getConditionExpression());
                }
            }
            for (org.flowable.bpmn.model.FlowElement element : process.getFlowElements()) {
                // 连线为边不是节点，其条件已并入 GATEWAY 行
                if (element instanceof org.flowable.bpmn.model.SequenceFlow) {
                    continue;
                }
                if (element.getId() == null) {
                    continue;
                }
                FlowableNodeConfig node = new FlowableNodeConfig();
                node.setNodeKey(element.getId());
                node.setNodeName(element.getName() != null ? element.getName() : element.getId());
                node.setOrderNum(order++);
                node.setNodeType(resolveNodeType(element));
                if (element instanceof org.flowable.bpmn.model.Gateway) {
                    node.setConditionExpr(buildConditionJson(gatewayConditions.get(element.getId())));
                }
                nodes.add(node);
            }
        }
        return nodes;
    }

    /**
     * 出边条件 Map → JSON 字符串，无有效条件返回 null；
     * 序列化失败仅告警并将条件置 null，不阻塞解析（条件解析为增强信息，不应影响保存主链路）
     */
    private String buildConditionJson(Map<String, String> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return null;
        }
        try {
            return CONDITION_JSON_MAPPER.writeValueAsString(conditions);
        } catch (JsonProcessingException e) {
            log.error("网关出边条件序列化 JSON 失败: conditions={}", conditions, e);
            return null;
        }
    }

    /**
     * BPMN 元素 → 节点类型映射（与 NodeType 前端约定一致）：
     * StartEvent→START；UserTask→APPROVAL；SendTask→CC（抄送节点约定用 sendTask 建模）；
     * Gateway（排他/并行/包容/事件）→GATEWAY；EndEvent→END；
     * 其他活动（Service/Script/BusinessRule/Receive/Manual/Task/CallActivity）→SERVICE；
     * 容器/其余元素（子流程/中间事件等）→OTHER，不再默认归 APPROVAL
     */
    private String resolveNodeType(org.flowable.bpmn.model.FlowElement element) {
        if (element instanceof org.flowable.bpmn.model.StartEvent) {
            return NodeType.START.name();
        }
        if (element instanceof org.flowable.bpmn.model.UserTask) {
            return NodeType.APPROVAL.name();
        }
        if (element instanceof org.flowable.bpmn.model.SendTask) {
            return NodeType.CC.name();
        }
        if (element instanceof org.flowable.bpmn.model.Gateway) {
            return NodeType.GATEWAY.name();
        }
        if (element instanceof org.flowable.bpmn.model.EndEvent) {
            return NodeType.END.name();
        }
        if (element instanceof org.flowable.bpmn.model.SubProcess) {
            return NodeType.OTHER.name();
        }
        if (element instanceof org.flowable.bpmn.model.Activity) {
            return NodeType.SERVICE.name();
        }
        return NodeType.OTHER.name();
    }
}
