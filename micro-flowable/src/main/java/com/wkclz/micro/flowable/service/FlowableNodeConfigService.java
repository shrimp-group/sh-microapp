package com.wkclz.micro.flowable.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wkclz.core.base.BaseEntity;
import com.wkclz.core.exception.ValidationException;
import com.wkclz.flowable.client.bean.req.DeployNodeStrategy;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.dto.ScriptAssigneeContext;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.enums.ApproveStrategy;
import com.wkclz.micro.flowable.bean.enums.NodeType;
import com.wkclz.micro.flowable.mapper.FlowableNodeConfigMapper;
import com.wkclz.micro.flowable.spi.FlowableOrgSpi;
import com.wkclz.mybatis.service.BaseService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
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

    /** 组织架构 SPI（角色成员/部门成员/主管链由业务系统提供），未实现时动态审批人类型提示"暂不支持" */
    @Resource
    private ObjectProvider<FlowableOrgSpi> flowableOrgSpiProvider;

    /**
     * 解析 BPMN XML 并与存量节点配置差量同步：按 nodeKey 对比，新增缺失节点、
     * 删除多余节点、更新名称/类型/顺序/网关条件变更的节点（保留人工审批配置 assigneeType/assigneeValue/formFields）。
     * 节点行按 (processCode, processVersion) 挂载。事务内执行 insertBatch + updateByIdSelective + deleteByIds
     * （同 micro-dict 差量同步模式）。
     * 使用 Flowable BPMN Model API（flowable-bpmn-model 由 sh-flowable-client 传递依赖引入）。
     * 若解析失败仅记录日志，不阻塞流程保存。
     */
    public void syncFromXml(String processCode, Integer processVersion, String xmlContent) {
        List<FlowableNodeConfig> parsedNodes;
        try {
            parsedNodes = parseNodes(xmlContent);
        } catch (Exception e) {
            log.warn("解析 BPMN XML 失败，跳过节点差量同步: processCode={}, processVersion={}", processCode, processVersion, e);
            return;
        }
        log.info("节点配置差量同步开始: processCode={}, processVersion={}, xmlNodes={}", processCode, processVersion, parsedNodes.size());

        List<FlowableNodeConfig> oldRows = selectByProcessCodeAndVersion(processCode, processVersion);
        // 首个命中行用于差异比对；nodeKey 为 null 的孤儿行与重复 nodeKey 的脏行不进 map，后续一并清理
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
                parsed.setProcessCode(processCode);
                parsed.setProcessVersion(processVersion);
                // insertBatch 空值也显式插入，NOT NULL 列 sort/empty_assignee_strategy/allow_self_select 需给定默认值
                parsed.setSort(0);
                parsed.setEmptyAssigneeStrategy(FlowableConstants.EMPTY_ASSIGNEE_STRATEGY_SKIP);
                parsed.setAllowSelfSelect(0);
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
        // 保留：nodeKey 命中本次解析的首个存量行；其余（nodeKey 为 null、重复脏行、XML 已移除节点）一并清理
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
        log.info("节点配置差量同步完成: processCode={}, processVersion={}, 新增={}, 更新={}, 删除={}",
                processCode, processVersion, inserts.size(), updates.size(), deleteIds.size());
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

    /** 删除流程全部版本的全部节点配置（流程删除时级联） */
    public void deleteByProcessCode(String processCode) {
        log.info("删除流程全部节点配置: processCode={}", processCode);
        FlowableNodeConfig param = new FlowableNodeConfig();
        param.setProcessCode(processCode);
        List<Long> ids = selectByEntity(param).stream()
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

    /** 查询指定版本的节点配置（按 sort, id 升序） */
    public List<FlowableNodeConfig> selectByProcessCodeAndVersion(String processCode, Integer processVersion) {
        FlowableNodeConfig param = new FlowableNodeConfig();
        param.setProcessCode(processCode);
        param.setProcessVersion(processVersion);
        return getNodeConfigList(param);
    }

    /**
     * 复制指定版本的节点配置到目标版本（新草稿创建时从最新已发布版本继承人工审批配置），
     * 目标版本已有配置时不复制（幂等保护）
     */
    public void copyToVersion(String processCode, Integer fromVersion, Integer toVersion) {
        List<FlowableNodeConfig> existing = selectByProcessCodeAndVersion(processCode, toVersion);
        if (!existing.isEmpty()) {
            log.info("目标版本节点配置已存在，跳过复制: processCode={}, toVersion={}", processCode, toVersion);
            return;
        }
        List<FlowableNodeConfig> source = selectByProcessCodeAndVersion(processCode, fromVersion);
        if (source.isEmpty()) {
            log.info("来源版本无节点配置，跳过复制: processCode={}, fromVersion={}", processCode, fromVersion);
            return;
        }
        List<FlowableNodeConfig> copies = new ArrayList<>();
        for (FlowableNodeConfig node : source) {
            FlowableNodeConfig copy = new FlowableNodeConfig();
            copy.setProcessCode(node.getProcessCode());
            copy.setProcessVersion(toVersion);
            copy.setNodeKey(node.getNodeKey());
            copy.setNodeName(node.getNodeName());
            copy.setNodeType(node.getNodeType());
            copy.setConditionExpr(node.getConditionExpr());
            copy.setAssigneeType(node.getAssigneeType());
            copy.setAssigneeValue(node.getAssigneeValue());
            copy.setEmptyAssigneeStrategy(node.getEmptyAssigneeStrategy());
            copy.setApproveStrategy(node.getApproveStrategy());
            copy.setApproveRatio(node.getApproveRatio());
            copy.setAllowSelfSelect(node.getAllowSelfSelect());
            copy.setFormFields(node.getFormFields());
            copy.setOrderNum(node.getOrderNum());
            copy.setSort(0);
            copies.add(copy);
        }
        insertBatch(copies);
        log.info("节点配置复制完成: processCode={}, fromVersion={}, toVersion={}, rows={}", processCode, fromVersion, toVersion, copies.size());
    }

    /** 自定义 SQL：按 sort, id 升序 */
    public List<FlowableNodeConfig> getNodeConfigList(FlowableNodeConfig entity) {
        return mapper.getNodeConfigList(entity);
    }

    /**
     * 运行态审批人回填：按流程编码批量查询最新已发布版本（含 DISABLED，排除草稿）的节点配置，入参为空返回空列表
     */
    public List<FlowableNodeConfig> selectLatestPublishedByProcessCodes(Collection<String> processCodes) {
        if (processCodes == null || processCodes.isEmpty()) {
            return Collections.emptyList();
        }
        return mapper.selectLatestPublishedByProcessCodes(processCodes);
    }

    /**
     * 部署时组装节点策略列表（传 sh-flowable-server 改写部署副本 BPMN 多实例配置）：
     * 多实例策略节点带策略与比例；SINGLE/未配置节点仅在审批人可解析时下发 SINGLE（改写单值 assignee 表达式）——
     * 静态可解析（USER 非空值/STARTER）、动态类型（ROLE/DEPT/LEADER/MULTI_LEADER）且业务系统已实现 FlowableOrgSpi，
     * 或自选节点（allowSelfSelect=1，无静态审批人也下发，保证发起注入的审批人变量生效）；
     * 非 APPROVAL 节点跳过
     */
    public List<DeployNodeStrategy> buildNodeStrategies(List<FlowableNodeConfig> nodes) {
        List<DeployNodeStrategy> strategies = new ArrayList<>();
        for (FlowableNodeConfig node : nodes) {
            if (!NodeType.APPROVAL.name().equals(node.getNodeType())) {
                continue;
            }
            DeployNodeStrategy strategy = new DeployNodeStrategy();
            strategy.setNodeKey(node.getNodeKey());
            if (node.getApproveStrategy() != null && ApproveStrategy.valueOf(node.getApproveStrategy()).isMultiInstance()) {
                strategy.setStrategy(node.getApproveStrategy());
                strategy.setRatio(node.getApproveRatio());
            } else if (isAssigneeResolvable(node) || isDynamicResolvableBySpi(node) || isSelfSelectNode(node)) {
                strategy.setStrategy(DeployNodeStrategy.STRATEGY_SINGLE);
            } else {
                continue;
            }
            strategies.add(strategy);
        }
        log.info("组装部署节点策略: nodes={}, strategies={}", nodes.size(), strategies.size());
        return strategies;
    }

    /**
     * 发起时按最新已发布版本节点配置解析审批人并生成引擎变量：
     * 多实例策略节点注入 assignees_<nodeKey> 列表（USER 按逗号拆分、STARTER 为发起人、
     * ROLE/DEPT/LEADER/MULTI_LEADER/SCRIPT 经 FlowableOrgSpi 动态解析）；SINGLE 节点在审批人可解析时注入 assignee_<nodeKey> 单值（多人配置取首个）。
     * 解析为空时按空审批人策略处理：SKIP 跳过（默认）/TO_ADMIN 转管理员（SPI getAdminUsers）/SUSPEND 中断发起；
     * 动态类型在业务系统未实现 FlowableOrgSpi 时抛"暂不支持"，中断发起并提示
     * 变量名与部署改写表达式配对（FlowableConstants.ASSIGNEE(S)_VAR_PREFIX）。
     * 无自选参数，委托 {@link #calculateAssigneeVariables(String, String, Map)}
     */
    public Map<String, Object> calculateAssigneeVariables(String processCode, String startUserId) {
        return calculateAssigneeVariables(processCode, startUserId, null);
    }

    /**
     * 发起时按最新已发布版本节点配置解析审批人并生成引擎变量（支持发起人自选审批人）：
     * selfSelectAssignees（nodeKey → 审批人用户编码列表）仅对 allowSelfSelect=1 的 APPROVAL 节点生效——
     * 多实例节点注入 assignees_<nodeKey> 列表、SINGLE 节点注入 assignee_<nodeKey> 单值（多人取首个并告警），
     * 自选节点跳过节点配置解析与空审批人策略；允许自选但未指定的节点仍按 assigneeType 配置解析，解析为空走空审批人策略；
     * 校验前置：任意 key 不存在/非 APPROVAL/未允许自选 → 抛 ValidationException「节点[xx]不允许发起人自选审批人」，
     * 自选列表清洗（trim/去空白/去重）后为空 → 抛 ValidationException「节点[xx]自选审批人不能为空」；
     * 变量名与部署改写表达式配对（FlowableConstants.ASSIGNEE(S)_VAR_PREFIX）
     */
    public Map<String, Object> calculateAssigneeVariables(String processCode, String startUserId, Map<String, List<String>> selfSelectAssignees) {
        log.info("解析发起审批人变量: processCode={}, startUserId={}, selfSelectNodes={}",
                processCode, startUserId, selfSelectAssignees == null ? 0 : selfSelectAssignees.size());
        List<FlowableNodeConfig> nodes = selectLatestPublishedByProcessCodes(List.of(processCode));
        validateSelfSelectAssignees(selfSelectAssignees, nodes);
        Map<String, Object> variables = new LinkedHashMap<>();
        for (FlowableNodeConfig node : nodes) {
            if (!NodeType.APPROVAL.name().equals(node.getNodeType())) {
                continue;
            }
            boolean multiInstance = node.getApproveStrategy() != null
                    && ApproveStrategy.valueOf(node.getApproveStrategy()).isMultiInstance();
            // 发起人自选：前置校验已保证该节点允许自选，清洗后直接注入，不走节点配置解析与空审批人策略
            if (selfSelectAssignees != null && selfSelectAssignees.containsKey(node.getNodeKey())) {
                List<String> selfSelected = cleanSelfSelectAssignees(node, selfSelectAssignees.get(node.getNodeKey()));
                if (multiInstance) {
                    variables.put(FlowableConstants.ASSIGNEES_VAR_PREFIX + node.getNodeKey(), selfSelected);
                } else {
                    if (selfSelected.size() > 1) {
                        log.warn("单审批人节点自选多人，仅取首个: processCode={}, nodeKey={}, total={}",
                                processCode, node.getNodeKey(), selfSelected.size());
                    }
                    variables.put(FlowableConstants.ASSIGNEE_VAR_PREFIX + node.getNodeKey(), selfSelected.getFirst());
                }
                continue;
            }
            List<String> assignees = resolveAssignees(node, processCode, startUserId);
            if (assignees.isEmpty()) {
                assignees = applyEmptyAssigneeStrategy(node, processCode);
            }
            if (multiInstance) {
                if (assignees.isEmpty()) {
                    log.warn("多实例节点审批人为空，运行时将跳过该节点: processCode={}, nodeKey={}, assigneeType={}",
                            processCode, node.getNodeKey(), node.getAssigneeType());
                }
                variables.put(FlowableConstants.ASSIGNEES_VAR_PREFIX + node.getNodeKey(), assignees);
            } else if (!assignees.isEmpty()) {
                if (assignees.size() > 1) {
                    log.warn("单审批人节点配置多人，仅取首个: processCode={}, nodeKey={}", processCode, node.getNodeKey());
                }
                variables.put(FlowableConstants.ASSIGNEE_VAR_PREFIX + node.getNodeKey(), assignees.getFirst());
            }
        }
        log.info("解析发起审批人变量完成: processCode={}, variables={}", processCode, variables.size());
        return variables;
    }

    /**
     * 自选审批人前置校验：key 必须命中最新已发布版本中「allowSelfSelect=1 的 APPROVAL 节点」，
     * 节点不存在/非 APPROVAL/未允许自选均抛业务异常（不静默忽略），避免节点遍历遗漏非法 key
     */
    private void validateSelfSelectAssignees(Map<String, List<String>> selfSelectAssignees, List<FlowableNodeConfig> nodes) {
        if (selfSelectAssignees == null || selfSelectAssignees.isEmpty()) {
            return;
        }
        Map<String, FlowableNodeConfig> approvalNodes = nodes.stream()
                .filter(n -> NodeType.APPROVAL.name().equals(n.getNodeType()) && n.getNodeKey() != null)
                .collect(Collectors.toMap(FlowableNodeConfig::getNodeKey, n -> n, (a, b) -> a));
        for (String nodeKey : selfSelectAssignees.keySet()) {
            FlowableNodeConfig node = approvalNodes.get(nodeKey);
            if (node == null || !isSelfSelectNode(node)) {
                log.warn("自选审批人节点校验失败: nodeKey={}, allowSelfSelect={}",
                        nodeKey, node == null ? null : node.getAllowSelfSelect());
                throw ValidationException.of("节点[" + (node == null ? nodeKey : node.getNodeName()) + "]不允许发起人自选审批人");
            }
        }
    }

    /** 自选审批人列表清洗：trim、过滤空白、按序去重，清洗后为空抛业务异常 */
    private List<String> cleanSelfSelectAssignees(FlowableNodeConfig node, List<String> rawAssignees) {
        List<String> cleaned = rawAssignees == null ? List.of() : rawAssignees.stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
        if (cleaned.isEmpty()) {
            log.warn("自选审批人列表清洗后为空: nodeKey={}", node.getNodeKey());
            throw ValidationException.of("节点[" + node.getNodeName() + "]自选审批人不能为空");
        }
        return cleaned;
    }

    /** 空审批人策略处理（解析结果为空时）：TO_ADMIN 转管理员、SUSPEND 中断发起、SKIP（默认）跳过 */
    private List<String> applyEmptyAssigneeStrategy(FlowableNodeConfig node, String processCode) {
        String strategy = node.getEmptyAssigneeStrategy();
        if (FlowableConstants.EMPTY_ASSIGNEE_STRATEGY_SUSPEND.equals(strategy)) {
            log.warn("节点审批人为空，按挂起策略中断发起: processCode={}, nodeKey={}", processCode, node.getNodeKey());
            throw ValidationException.of("节点[" + node.getNodeName() + "]审批人为空，已按挂起策略中断，请配置审批人或联系管理员");
        }
        if (FlowableConstants.EMPTY_ASSIGNEE_STRATEGY_TO_ADMIN.equals(strategy)) {
            FlowableOrgSpi spi = flowableOrgSpiProvider.getIfAvailable();
            if (spi == null) {
                log.warn("转管理员策略未支持: nodeKey={}", node.getNodeKey());
                throw ValidationException.of("暂不支持转管理员策略，业务系统未实现 FlowableOrgSpi");
            }
            List<String> admins = spi.getAdminUsers();
            if (admins == null || admins.isEmpty()) {
                log.warn("转管理员策略管理员为空，回退跳过: processCode={}, nodeKey={}", processCode, node.getNodeKey());
                return List.of();
            }
            log.info("空审批人转管理员: processCode={}, nodeKey={}, admins={}", processCode, node.getNodeKey(), admins.size());
            return admins;
        }
        log.warn("节点审批人为空，按跳过策略处理: processCode={}, nodeKey={}, strategy={}",
                processCode, node.getNodeKey(), strategy);
        return List.of();
    }

    /** 审批人是否可静态解析：USER 类型且配置值非空，或 STARTER 类型 */
    private boolean isAssigneeResolvable(FlowableNodeConfig node) {
        return (FlowableConstants.ASSIGNEE_TYPE_USER.equals(node.getAssigneeType())
                && node.getAssigneeValue() != null && !node.getAssigneeValue().isEmpty())
                || FlowableConstants.ASSIGNEE_TYPE_STARTER.equals(node.getAssigneeType());
    }

    /** 自选节点（allowSelfSelect=1）：无静态审批人也可下发 SINGLE 策略，发起注入的审批人变量才能生效 */
    private boolean isSelfSelectNode(FlowableNodeConfig node) {
        return node.getAllowSelfSelect() != null && node.getAllowSelfSelect() == 1;
    }

    /** 动态审批人类型（ROLE/DEPT/LEADER/MULTI_LEADER/SCRIPT）：解析依赖业务系统实现 FlowableOrgSpi */
    private boolean isDynamicAssigneeType(String assigneeType) {
        return FlowableConstants.ASSIGNEE_TYPE_ROLE.equals(assigneeType)
                || FlowableConstants.ASSIGNEE_TYPE_DEPT.equals(assigneeType)
                || FlowableConstants.ASSIGNEE_TYPE_LEADER.equals(assigneeType)
                || FlowableConstants.ASSIGNEE_TYPE_MULTI_LEADER.equals(assigneeType)
                || FlowableConstants.ASSIGNEE_TYPE_SCRIPT.equals(assigneeType);
    }

    /** 动态审批人类型是否当前可解析：业务系统已实现 FlowableOrgSpi */
    private boolean isDynamicResolvableBySpi(FlowableNodeConfig node) {
        return isDynamicAssigneeType(node.getAssigneeType())
                && flowableOrgSpiProvider.getIfAvailable() != null;
    }

    /** 动态审批人类型中文名（"暂不支持"提示用） */
    private String dynamicTypeDesc(String assigneeType) {
        if (FlowableConstants.ASSIGNEE_TYPE_ROLE.equals(assigneeType)) {
            return "角色";
        }
        if (FlowableConstants.ASSIGNEE_TYPE_DEPT.equals(assigneeType)) {
            return "部门";
        }
        if (FlowableConstants.ASSIGNEE_TYPE_LEADER.equals(assigneeType)) {
            return "直属上级";
        }
        if (FlowableConstants.ASSIGNEE_TYPE_SCRIPT.equals(assigneeType)) {
            return "脚本";
        }
        return "连续多级主管";
    }

    /**
     * 解析单节点审批人/抄送目标集合（不套用空审批人策略，策略由调用方决定）：
     * USER 按逗号拆分、STARTER 为发起人、ROLE/DEPT 按编码经 SPI 解析成员、
     * LEADER 为发起人直属上级、MULTI_LEADER 为发起人连续多级主管（assigneeValue 存级数，正整数）、
     * SCRIPT 经 SPI 脚本解析（assigneeValue 为脚本标识/内容）；
     * 动态类型在 SPI 未实现时抛 ValidationException 提示"暂不支持"。
     * 包内可见：发起审批人变量注入与抄送目标解析（FlowableCcService）共用
     */
    List<String> resolveAssignees(FlowableNodeConfig node, String processCode, String startUserId) {
        String type = node.getAssigneeType();
        if (FlowableConstants.ASSIGNEE_TYPE_USER.equals(type) && isAssigneeResolvable(node)) {
            return Arrays.stream(node.getAssigneeValue().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
        }
        if (FlowableConstants.ASSIGNEE_TYPE_STARTER.equals(type)
                && startUserId != null && !startUserId.isEmpty()) {
            return List.of(startUserId);
        }
        if (!isDynamicAssigneeType(type)) {
            return List.of();
        }
        FlowableOrgSpi spi = flowableOrgSpiProvider.getIfAvailable();
        if (spi == null) {
            log.warn("动态审批人解析未支持: nodeKey={}, assigneeType={}", node.getNodeKey(), type);
            throw ValidationException.of("暂不支持按" + dynamicTypeDesc(type) + "解析审批人，业务系统未实现 FlowableOrgSpi");
        }
        List<String> users = resolveDynamicBySpi(node, processCode, startUserId, spi);
        log.info("动态解析审批人完成: nodeKey={}, assigneeType={}, assigneeValue={}, users={}",
                node.getNodeKey(), type, node.getAssigneeValue(), users.size());
        return users;
    }

    /** 动态类型 SPI 解析：配置值/发起人缺失告警返回空集合，SPI 返回 null 兜底为空集合 */
    private List<String> resolveDynamicBySpi(FlowableNodeConfig node, String processCode, String startUserId, FlowableOrgSpi spi) {
        String type = node.getAssigneeType();
        String value = node.getAssigneeValue();
        List<String> users = List.of();
        if (FlowableConstants.ASSIGNEE_TYPE_ROLE.equals(type) || FlowableConstants.ASSIGNEE_TYPE_DEPT.equals(type)) {
            if (value == null || value.isEmpty()) {
                log.warn("动态审批人配置值为空: nodeKey={}, assigneeType={}", node.getNodeKey(), type);
                return users;
            }
            users = FlowableConstants.ASSIGNEE_TYPE_ROLE.equals(type)
                    ? spi.getRoleUsers(value) : spi.getDeptUsers(value);
        } else if (FlowableConstants.ASSIGNEE_TYPE_SCRIPT.equals(type)) {
            if (value == null || value.isEmpty()) {
                log.warn("动态审批人配置值为空: nodeKey={}, assigneeType={}", node.getNodeKey(), type);
                return users;
            }
            ScriptAssigneeContext context = new ScriptAssigneeContext(processCode, node.getNodeKey(), startUserId);
            users = spi.resolveScriptUsers(value, context);
        } else {
            int levels = FlowableConstants.ASSIGNEE_TYPE_LEADER.equals(type) ? 1 : parseMultiLeaderLevels(node);
            if (startUserId == null || startUserId.isEmpty()) {
                log.warn("发起人为空，无法解析主管链: nodeKey={}, assigneeType={}", node.getNodeKey(), type);
                return users;
            }
            users = spi.getLeaderChain(startUserId, levels);
        }
        return users == null ? List.of() : users;
    }

    /** MULTI_LEADER 级数解析（assigneeValue 存正整数），非法时抛业务异常 */
    private int parseMultiLeaderLevels(FlowableNodeConfig node) {
        String value = node.getAssigneeValue() == null ? "" : node.getAssigneeValue().trim();
        int levels;
        try {
            levels = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            levels = 0;
        }
        if (levels <= 0) {
            log.warn("MULTI_LEADER 级数配置非法: nodeKey={}, assigneeValue={}", node.getNodeKey(), value);
            throw ValidationException.of("连续多级主管审批人级数配置非法，应为正整数: " + node.getAssigneeValue());
        }
        return levels;
    }

    /** 按流程编码分组最新已发布版本节点配置（供任务/申请列表回填审批人时复用） */
    public Map<String, List<FlowableNodeConfig>> groupByProcessCode(Collection<String> processCodes) {
        Map<String, List<FlowableNodeConfig>> nodeMap = new HashMap<>();
        for (FlowableNodeConfig node : selectLatestPublishedByProcessCodes(processCodes)) {
            if (node.getProcessCode() == null) {
                continue;
            }
            nodeMap.computeIfAbsent(node.getProcessCode(), k -> new ArrayList<>()).add(node);
        }
        return nodeMap;
    }

    /**
     * 处理人展示文本纯计算重载，节点配置由调用方批量查询后传入：
     * 引擎受理人优先；USER/ROLE/DEPT 取节点配置值，STARTER 取发起人，LEADER/MULTI_LEADER 取类型描述，其余 '-'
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
            case FlowableConstants.ASSIGNEE_TYPE_LEADER:
                return "直属上级";
            case FlowableConstants.ASSIGNEE_TYPE_SCRIPT:
                return "脚本";
            case FlowableConstants.ASSIGNEE_TYPE_MULTI_LEADER:
                return node.getAssigneeValue() != null && !node.getAssigneeValue().isEmpty()
                        ? node.getAssigneeValue() + "级主管" : FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER;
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
     * 出边条件 Map → JSON 字符串，无有效条件返回 null
     */
    private String buildConditionJson(Map<String, String> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return null;
        }
        return CONDITION_JSON_MAPPER.valueToTree(conditions).toString();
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
