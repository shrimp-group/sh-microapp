package com.wkclz.micro.flowable.service;

import com.wkclz.core.exception.ValidationException;
import com.wkclz.flowable.client.bean.req.DeployNodeStrategy;
import com.wkclz.micro.flowable.bean.constant.FlowableConstants;
import com.wkclz.micro.flowable.bean.dto.ScriptAssigneeContext;
import com.wkclz.micro.flowable.bean.entity.FlowableNodeConfig;
import com.wkclz.micro.flowable.bean.enums.NodeType;
import com.wkclz.micro.flowable.mapper.FlowableNodeConfigMapper;
import com.wkclz.micro.flowable.spi.FlowableOrgSpi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 节点配置服务单元测试（纯 Mockito，BPMN 解析走真实 flowable-bpmn-converter）
 * 覆盖：XML 差量同步（新增/更新/删除/解析失败跳过）、版本复制、
 * 节点元素类型映射、处理人展示文本全分支、最新已发布版本批量查询与分组、
 * SPI 动态审批人解析（ROLE/DEPT/LEADER/MULTI_LEADER + 未实现时"暂不支持"）、
 * 发起人自选审批人（多实例注入清洗列表/SINGLE 取首个/未指定走配置解析与空策略/校验拒绝/部署 SINGLE 下发）
 */
@ExtendWith(MockitoExtension.class)
class FlowableNodeConfigServiceTest {

    @Mock
    private FlowableNodeConfigMapper mapper;

    @Mock
    private ObjectProvider<FlowableOrgSpi> orgSpiProvider;

    private FlowableNodeConfigService service;

    @BeforeEach
    void setUp() {
        // BaseService 泛型 mapper 字段 @InjectMocks 注入不了，手动反射注入
        service = new FlowableNodeConfigService();
        ReflectionTestUtils.setField(service, "mapper", mapper);
        ReflectionTestUtils.setField(service, "flowableOrgSpiProvider", orgSpiProvider);
    }

    /** 覆盖全部节点元素类型（start/userTask/gateway/end/serviceTask/连线）与无 name 元素 */
    private static final String XML_ALL_TYPES = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL" targetNamespace="ns">
              <process id="flow_1" name="p" isExecutable="true">
                <startEvent id="start_1" />
                <userTask id="task_1" name="审批" />
                <sendTask id="cc_1" name="抄送" />
                <exclusiveGateway id="gw_1" name="网关" />
                <endEvent id="end_1" />
                <serviceTask id="svc_1" name="服务" />
                <subProcess id="sub_1" name="子流程" />
                <sequenceFlow id="f1" sourceRef="start_1" targetRef="task_1" />
                <userTask name="无 id 任务" />
              </process>
            </definitions>
            """;

    private static final String XML_MINIMAL = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL" targetNamespace="ns">
              <process id="flow_1" name="p" isExecutable="true">
                <userTask id="task_1" name="审批" />
                <endEvent id="task_9" />
              </process>
            </definitions>
            """;

    /** 网关双出边各带条件表达式 + 无条件出边 */
    private static final String XML_GATEWAY_CONDITIONS = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" targetNamespace="ns">
              <process id="flow_1" name="p" isExecutable="true">
                <startEvent id="start_1" />
                <userTask id="task_1" name="审批" />
                <exclusiveGateway id="gw_1" name="网关" />
                <sequenceFlow id="f_big" sourceRef="gw_1" targetRef="task_2">
                  <conditionExpression xsi:type="tFormalExpression">${amount &gt; 1000}</conditionExpression>
                </sequenceFlow>
                <sequenceFlow id="f_small" sourceRef="gw_1" targetRef="task_3">
                  <conditionExpression xsi:type="tFormalExpression">${amount &lt;= 1000}</conditionExpression>
                </sequenceFlow>
                <sequenceFlow id="f_plain" sourceRef="gw_1" targetRef="task_1" />
                <userTask id="task_2" name="大额审批" />
                <userTask id="task_3" name="小额审批" />
                <endEvent id="end_1" />
              </process>
            </definitions>
            """;

    /** 网关无条件出边（用于验证条件清除） */
    private static final String XML_GATEWAY_NO_CONDITION = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL" targetNamespace="ns">
              <process id="flow_1" name="p" isExecutable="true">
                <exclusiveGateway id="gw_1" name="网关" />
                <sequenceFlow id="f_plain" sourceRef="gw_1" targetRef="end_1" />
                <endEvent id="end_1" />
              </process>
            </definitions>
            """;

    /** 未枚举元素（中间捕获事件）兜底映射 OTHER */
    private static final String XML_INTERMEDIATE_EVENT = """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL" targetNamespace="ns">
              <process id="flow_1" name="p" isExecutable="true">
                <intermediateCatchEvent id="ic_1" name="等待" />
              </process>
            </definitions>
            """;

    private FlowableNodeConfig node(Long id, String processCode, Integer processVersion,
                                    String nodeKey, String nodeName, String nodeType, Integer orderNum) {
        FlowableNodeConfig n = new FlowableNodeConfig();
        n.setId(id);
        n.setProcessCode(processCode);
        n.setProcessVersion(processVersion);
        n.setNodeKey(nodeKey);
        n.setNodeName(nodeName);
        n.setNodeType(nodeType);
        n.setOrderNum(orderNum);
        return n;
    }

    @Test
    void syncFromXmlShouldSkipWhenXmlInvalid() {
        // 解析失败仅告警不阻塞：无任何 mapper 交互
        service.syncFromXml("flow_1", 1, "not-a-bpmn-xml");
        verify(mapper, never()).getNodeConfigList(any(FlowableNodeConfig.class));
    }

    @Test
    void syncFromXmlShouldSkipWhenXmlBlank() {
        service.syncFromXml("flow_1", 1, "");
        verify(mapper, never()).getNodeConfigList(any(FlowableNodeConfig.class));
    }

    @Test
    void syncFromXmlShouldInsertAllWhenNoOldNodes() {
        when(mapper.getNodeConfigList(any(FlowableNodeConfig.class))).thenReturn(List.of());

        service.syncFromXml("flow_1", 2, XML_MINIMAL);

        // 首次同步：全部新增，processCode/processVersion/sort 显式赋值
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FlowableNodeConfig>> captor = ArgumentCaptor.forClass(List.class);
        verify(mapper).insertBatch(captor.capture());
        List<FlowableNodeConfig> inserts = captor.getValue();
        assertEquals(2, inserts.size());
        assertEquals("flow_1", inserts.get(0).getProcessCode());
        assertEquals(2, inserts.get(0).getProcessVersion());
        assertEquals(0, inserts.get(0).getSort());
        assertEquals("task_1", inserts.get(0).getNodeKey());
        assertEquals("审批", inserts.get(0).getNodeName());
        assertEquals(NodeType.APPROVAL.name(), inserts.get(0).getNodeType());
        // 无删除
        verify(mapper, never()).deleteByIdsEntity(any(FlowableNodeConfig.class));
    }

    @Test
    void syncFromXmlShouldMapAllElementTypes() {
        when(mapper.getNodeConfigList(any(FlowableNodeConfig.class))).thenReturn(List.of());

        service.syncFromXml("flow_1", 1, XML_ALL_TYPES);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FlowableNodeConfig>> captor = ArgumentCaptor.forClass(List.class);
        verify(mapper).insertBatch(captor.capture());
        List<FlowableNodeConfig> inserts = captor.getValue();
        // 无 id 元素与连线（sequenceFlow）跳过，节点按出现顺序 7 个
        assertEquals(7, inserts.size());
        assertEquals(NodeType.START.name(), inserts.get(0).getNodeType());
        assertEquals("start_1", inserts.get(0).getNodeName());
        assertEquals(NodeType.APPROVAL.name(), inserts.get(1).getNodeType());
        // sendTask 映射抄送，serviceTask 映射服务，子流程映射其他，均不再默认归审批
        assertEquals(NodeType.CC.name(), inserts.get(2).getNodeType());
        assertEquals(NodeType.GATEWAY.name(), inserts.get(3).getNodeType());
        assertEquals(NodeType.END.name(), inserts.get(4).getNodeType());
        assertEquals(NodeType.SERVICE.name(), inserts.get(5).getNodeType());
        assertEquals(NodeType.OTHER.name(), inserts.get(6).getNodeType());
        // 连线 f1 与无 id 任务不生成节点行
        assertEquals(6, inserts.get(6).getOrderNum());
    }

    @Test
    void syncFromXmlShouldParseGatewayConditions() {
        when(mapper.getNodeConfigList(any(FlowableNodeConfig.class))).thenReturn(List.of());

        service.syncFromXml("flow_1", 1, XML_GATEWAY_CONDITIONS);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FlowableNodeConfig>> captor = ArgumentCaptor.forClass(List.class);
        verify(mapper).insertBatch(captor.capture());
        List<FlowableNodeConfig> inserts = captor.getValue();
        // 网关行承载出边条件 JSON（按 XML 文档顺序，无条件出边不进 JSON）
        FlowableNodeConfig gateway = inserts.stream()
                .filter(n -> "gw_1".equals(n.getNodeKey())).findFirst().orElseThrow();
        assertEquals("{\"f_big\":\"${amount > 1000}\",\"f_small\":\"${amount <= 1000}\"}", gateway.getConditionExpr());
        // 非网关节点无条件
        assertEquals(null, inserts.get(0).getConditionExpr());
    }

    @Test
    void syncFromXmlShouldMapUnknownElementToOther() {
        when(mapper.getNodeConfigList(any(FlowableNodeConfig.class))).thenReturn(List.of());

        service.syncFromXml("flow_1", 1, XML_INTERMEDIATE_EVENT);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FlowableNodeConfig>> captor = ArgumentCaptor.forClass(List.class);
        verify(mapper).insertBatch(captor.capture());
        List<FlowableNodeConfig> inserts = captor.getValue();
        // 中间捕获事件等未枚举元素兜底映射 OTHER
        assertEquals(1, inserts.size());
        assertEquals(NodeType.OTHER.name(), inserts.get(0).getNodeType());
        assertEquals("ic_1", inserts.get(0).getNodeKey());
        assertEquals("等待", inserts.get(0).getNodeName());
    }

    @Test
    void syncFromXmlShouldUpdateChangedAndDeleteMissing() {
        // 存量：task_1 无变化；task_2 已在 XML 中移除需删除；task_9 存在于 XML 但名称/类型/顺序变化需更新
        List<FlowableNodeConfig> oldNodes = List.of(
                node(1L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0),
                node(2L, "flow_1", 1, "task_2", "旧任务", NodeType.APPROVAL.name(), 2),
                node(3L, "flow_1", 1, "task_9", "旧名称", NodeType.START.name(), 9));
        when(mapper.getNodeConfigList(any(FlowableNodeConfig.class))).thenReturn(oldNodes);

        service.syncFromXml("flow_1", 1, XML_MINIMAL);

        // task_9 被更新为 XML 中的新值（无 name 时 nodeName 取 id，endEvent → END，顺序 1）
        verify(mapper).updateByIdSelective(argThatUpdate("task_9", "task_9", NodeType.END.name(), 1));
        // task_2 被删除
        verify(mapper).deleteByIdsEntity(argThatDelete(List.of(2L)));
        // 无新增
        verify(mapper, never()).insertBatch(anyList());
    }

    @Test
    void syncFromXmlShouldDeleteOrphanRows() {
        // 存量含脏数据：nodeKey 为 null 的孤儿行与重复 nodeKey 行，随差量同步一并清理，仅保留首个命中行
        FlowableNodeConfig nullKeyRow = node(10L, "flow_1", 1, null, "脏数据", NodeType.APPROVAL.name(), 0);
        FlowableNodeConfig keepRow = node(11L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        FlowableNodeConfig dupRow = node(12L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        when(mapper.getNodeConfigList(any(FlowableNodeConfig.class))).thenReturn(List.of(nullKeyRow, keepRow, dupRow));

        service.syncFromXml("flow_1", 1, XML_MINIMAL);

        // task_1 命中解析结果无变化：无更新；nodeKey 为 null 的行与重复行被清理；XML 中新增节点正常插入
        verify(mapper, never()).updateByIdSelective(any(FlowableNodeConfig.class));
        verify(mapper).deleteByIdsEntity(argThatDelete(List.of(10L, 12L)));
    }

    private FlowableNodeConfig argThatUpdate(String nodeKey, String nodeName, String nodeType, Integer orderNum) {
        return org.mockito.ArgumentMatchers.argThat(update -> {
            FlowableNodeConfig n = (FlowableNodeConfig) update;
            return nodeKey.equals(n.getNodeKey()) && nodeName.equals(n.getNodeName())
                    && nodeType.equals(n.getNodeType()) && orderNum.equals(n.getOrderNum());
        });
    }

    @Test
    void syncFromXmlShouldKeepManualConfigAndRefreshCondition() {
        // 存量：网关（旧条件 + 人工配置）与人工配置过的审批节点
        FlowableNodeConfig gwOld = node(1L, "flow_1", 1, "gw_1", "网关", NodeType.GATEWAY.name(), 2);
        gwOld.setConditionExpr("{\"f_old\":\"${old > 0}\"}");
        gwOld.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        gwOld.setAssigneeValue("U1");
        FlowableNodeConfig taskOld = node(2L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 1);
        taskOld.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_ROLE);
        taskOld.setAssigneeValue("ROLE_X");
        taskOld.setFormFields("{\"amount\":\"RW\"}");
        when(mapper.getNodeConfigList(any(FlowableNodeConfig.class))).thenReturn(List.of(gwOld, taskOld));

        service.syncFromXml("flow_1", 1, XML_GATEWAY_CONDITIONS);

        // 网关条件随 XML 更新且人工配置保留
        verify(mapper).updateByIdSelective(org.mockito.ArgumentMatchers.argThat(update -> {
            FlowableNodeConfig n = (FlowableNodeConfig) update;
            return "gw_1".equals(n.getNodeKey())
                    && "{\"f_big\":\"${amount > 1000}\",\"f_small\":\"${amount <= 1000}\"}".equals(n.getConditionExpr())
                    && FlowableConstants.ASSIGNEE_TYPE_USER.equals(n.getAssigneeType())
                    && "U1".equals(n.getAssigneeValue());
        }));
        // 审批节点：名称/类型/顺序/条件均未变化，无更新行，人工配置不被触碰
        verify(mapper, org.mockito.Mockito.times(1)).updateByIdSelective(any(FlowableNodeConfig.class));
        // task_2/task_3/end_1/start_1 为新增节点
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FlowableNodeConfig>> captor = ArgumentCaptor.forClass(List.class);
        verify(mapper).insertBatch(captor.capture());
        assertEquals(4, captor.getValue().size());
    }

    @Test
    void syncFromXmlShouldClearConditionWhenRemovedFromXml() {
        // 存量网关带条件，新 XML 已无条件出边 → 条件以空串清除（updateByIdSelective 不写 null）
        FlowableNodeConfig gwOld = node(1L, "flow_1", 1, "gw_1", "网关", NodeType.GATEWAY.name(), 0);
        gwOld.setConditionExpr("{\"f_big\":\"${amount > 1000}\"}");
        FlowableNodeConfig endOld = node(2L, "flow_1", 1, "end_1", "结束", NodeType.END.name(), 2);
        when(mapper.getNodeConfigList(any(FlowableNodeConfig.class))).thenReturn(List.of(gwOld, endOld));

        service.syncFromXml("flow_1", 1, XML_GATEWAY_NO_CONDITION);

        // 网关条件清除为空串；end 节点仅顺序变化（0/2 → 1）随更新
        verify(mapper).updateByIdSelective(org.mockito.ArgumentMatchers.argThat(update -> {
            FlowableNodeConfig n = (FlowableNodeConfig) update;
            return "gw_1".equals(n.getNodeKey()) && FlowableConstants.EMPTY_CONDITION_EXPR.equals(n.getConditionExpr());
        }));
        // gw_1 与 end_1 各一条更新
        verify(mapper, org.mockito.Mockito.times(2)).updateByIdSelective(any(FlowableNodeConfig.class));
        verify(mapper, never()).insertBatch(anyList());
    }

    private FlowableNodeConfig argThatDelete(List<Long> expectedIds) {
        return org.mockito.ArgumentMatchers.argThat(param -> ((FlowableNodeConfig) param).getIds().equals(expectedIds));
    }

    @Test
    void deleteByProcessCodeShouldDeleteExistingNodes() {
        FlowableNodeConfig old = node(7L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        when(mapper.selectByEntity(any(FlowableNodeConfig.class))).thenReturn(List.of(old));

        service.deleteByProcessCode("flow_1");

        verify(mapper).deleteByIdsEntity(argThatDelete(List.of(7L)));
    }

    @Test
    void deleteByProcessCodeShouldSkipWhenNoNodes() {
        when(mapper.selectByEntity(any(FlowableNodeConfig.class))).thenReturn(List.of());

        service.deleteByProcessCode("flow_1");

        verify(mapper, never()).deleteByIdsEntity(any(FlowableNodeConfig.class));
    }

    @Test
    void copyToVersionShouldSkipWhenTargetExists() {
        when(mapper.getNodeConfigList(any(FlowableNodeConfig.class)))
                .thenReturn(List.of(node(9L, "flow_1", 2, "task_1", "审批", NodeType.APPROVAL.name(), 0)))
                .thenReturn(List.of());

        service.copyToVersion("flow_1", 1, 2);

        // 目标版本已有配置，幂等跳过
        verify(mapper, never()).insertBatch(anyList());
    }

    @Test
    void copyToVersionShouldSkipWhenSourceEmpty() {
        when(mapper.getNodeConfigList(any(FlowableNodeConfig.class))).thenReturn(List.of());

        service.copyToVersion("flow_1", 1, 2);

        verify(mapper, never()).insertBatch(anyList());
    }

    @Test
    void copyToVersionShouldCopyManualConfig() {
        FlowableNodeConfig source = node(1L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        source.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        source.setAssigneeValue("U5");
        source.setAllowSelfSelect(1);
        source.setFormFields("{}");
        source.setConditionExpr("{\"f1\":\"${a>1}\"}");
        when(mapper.getNodeConfigList(any(FlowableNodeConfig.class)))
                .thenReturn(List.of())
                .thenReturn(List.of(source));

        service.copyToVersion("flow_1", 1, 2);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<FlowableNodeConfig>> captor = ArgumentCaptor.forClass(List.class);
        verify(mapper).insertBatch(captor.capture());
        List<FlowableNodeConfig> copies = captor.getValue();
        assertEquals(1, copies.size());
        FlowableNodeConfig copy = copies.get(0);
        // 人工配置随行复制，版本号改为目标版本，sort 归零
        assertEquals("flow_1", copy.getProcessCode());
        assertEquals(2, copy.getProcessVersion());
        assertEquals("task_1", copy.getNodeKey());
        assertEquals(FlowableConstants.ASSIGNEE_TYPE_USER, copy.getAssigneeType());
        assertEquals("U5", copy.getAssigneeValue());
        // 自选开关随行继承
        assertEquals(1, copy.getAllowSelfSelect());
        assertEquals("{}", copy.getFormFields());
        assertEquals("{\"f1\":\"${a>1}\"}", copy.getConditionExpr());
        assertEquals(0, copy.getSort());
    }

    @Test
    void getNodeConfigListShouldDelegateToMapper() {
        FlowableNodeConfig row = new FlowableNodeConfig();
        doReturn(List.of(row)).when(mapper).getNodeConfigList(any(FlowableNodeConfig.class));

        List<FlowableNodeConfig> list = service.getNodeConfigList(new FlowableNodeConfig());

        assertEquals(1, list.size());
        assertSame(row, list.get(0));
    }

    @Test
    void selectLatestPublishedByProcessCodesShouldShortCircuitOnBlank() {
        assertTrue(service.selectLatestPublishedByProcessCodes(null).isEmpty());
        assertTrue(service.selectLatestPublishedByProcessCodes(List.of()).isEmpty());
    }

    @Test
    void selectLatestPublishedByProcessCodesShouldDelegate() {
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(new FlowableNodeConfig()));

        assertEquals(1, service.selectLatestPublishedByProcessCodes(List.of("flow_1")).size());
    }

    @Test
    void groupByProcessCodeShouldGroupAndSkipBlankProcessCode() {
        FlowableNodeConfig a1 = node(1L, "flow_1", 2, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        FlowableNodeConfig a2 = node(2L, "flow_1", 2, "task_2", "审批2", NodeType.APPROVAL.name(), 1);
        FlowableNodeConfig blank = node(3L, null, 2, "task_3", "无流程", NodeType.APPROVAL.name(), 2);
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(a1, a2, blank));

        Map<String, List<FlowableNodeConfig>> map = service.groupByProcessCode(List.of("flow_1", "flow_2"));

        assertEquals(1, map.size());
        assertEquals(2, map.get("flow_1").size());
    }

    @Test
    void calcAssigneeTextShouldPreferEngineAssignee() {
        assertEquals("U9", service.calcAssigneeText("task_1", "U9", "U1", List.of()));
        // 空字符串视为无引擎受理人
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER, service.calcAssigneeText("task_1", "", "U1", null));
    }

    @Test
    void calcAssigneeTextShouldReturnPlaceholderWhenInputBlank() {
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER, service.calcAssigneeText(null, null, "U1", List.of()));
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER, service.calcAssigneeText("", null, "U1", List.of()));
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER, service.calcAssigneeText("task_1", null, "U1", null));
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER, service.calcAssigneeText("task_1", null, "U1", List.of()));
    }

    @Test
    void calcAssigneeTextShouldReturnPlaceholderWhenNodeMissing() {
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER,
                service.calcAssigneeText("task_x", null, "U1", List.of(node(1L, "flow_1", 1, "task_1", "审批", "USER", 0))));
    }

    @Test
    void calcAssigneeTextShouldReturnPlaceholderWhenAssigneeTypeBlank() {
        FlowableNodeConfig noType = node(1L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        noType.setAssigneeType(null);
        FlowableNodeConfig emptyType = node(1L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        emptyType.setAssigneeType("");
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER,
                service.calcAssigneeText("task_1", null, "U1", List.of(noType)));
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER,
                service.calcAssigneeText("task_1", null, "U1", List.of(emptyType)));
    }

    @Test
    void calcAssigneeTextShouldReturnValueForUserType() {
        FlowableNodeConfig n = node(1L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        n.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        n.setAssigneeValue("U5");
        assertEquals("U5", service.calcAssigneeText("task_1", null, "U1", List.of(n)));
    }

    @Test
    void calcAssigneeTextShouldReturnPlaceholderWhenUserValueBlank() {
        FlowableNodeConfig n = node(1L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        n.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_ROLE);
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER,
                service.calcAssigneeText("task_1", null, "U1", List.of(n)));
        FlowableNodeConfig empty = node(1L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        empty.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_DEPT);
        empty.setAssigneeValue("");
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER,
                service.calcAssigneeText("task_1", null, "U1", List.of(empty)));
    }

    @Test
    void calcAssigneeTextShouldReturnStarterOrPlaceholder() {
        FlowableNodeConfig n = node(1L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        n.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_STARTER);
        assertEquals("U1", service.calcAssigneeText("task_1", null, "U1", List.of(n)));
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER,
                service.calcAssigneeText("task_1", null, null, List.of(n)));
    }

    @Test
    void calcAssigneeTextShouldReturnPlaceholderForUnknownType() {
        FlowableNodeConfig n = node(1L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        n.setAssigneeType("UNKNOWN");
        n.setAssigneeValue("U5");
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER,
                service.calcAssigneeText("task_1", null, "U1", List.of(n)));
    }

    @Test
    void calcAssigneeTextShouldReturnLeaderTypeText() {
        FlowableNodeConfig leader = node(1L, "flow_1", 1, "task_1", "审批", NodeType.APPROVAL.name(), 0);
        leader.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_LEADER);
        assertEquals("直属上级", service.calcAssigneeText("task_1", null, "U1", List.of(leader)));
        FlowableNodeConfig script = node(3L, "flow_1", 1, "task_3", "审批", NodeType.APPROVAL.name(), 2);
        script.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_SCRIPT);
        assertEquals("脚本", service.calcAssigneeText("task_3", null, "U1", List.of(leader, script)));
        FlowableNodeConfig multiLeader = node(2L, "flow_1", 1, "task_2", "审批", NodeType.APPROVAL.name(), 1);
        multiLeader.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_MULTI_LEADER);
        multiLeader.setAssigneeValue("2");
        assertEquals("2级主管", service.calcAssigneeText("task_2", null, "U1", List.of(leader, script, multiLeader)));
        multiLeader.setAssigneeValue("");
        assertEquals(FlowableConstants.EMPTY_ASSIGNEE_PLACEHOLDER,
                service.calcAssigneeText("task_2", null, "U1", List.of(multiLeader)));
    }

    @Test
    void buildNodeStrategiesShouldMapMultiInstanceAndResolvableSingle() {
        FlowableNodeConfig ratio = approvalNode("task_1");
        ratio.setApproveStrategy("COUNTERSIGN_RATIO");
        ratio.setApproveRatio(new java.math.BigDecimal("0.5"));
        FlowableNodeConfig singleUser = approvalNode("task_2");
        singleUser.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        singleUser.setAssigneeValue("U5");
        FlowableNodeConfig singleStarter = approvalNode("task_3");
        singleStarter.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_STARTER);
        FlowableNodeConfig roleNoStrategy = approvalNode("task_4");
        roleNoStrategy.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_ROLE);
        FlowableNodeConfig ccNode = node(5L, "flow_1", 1, "cc_1", "抄送", NodeType.CC.name(), 4);

        List<DeployNodeStrategy> strategies =
                service.buildNodeStrategies(List.of(ratio, singleUser, singleStarter, roleNoStrategy, ccNode));

        // 多实例策略带比例；SINGLE 仅在审批人可解析（USER 非空/STARTER）时下发；
        // ROLE 动态类型未实现 SPI 时跳过（getIfAvailable 默认返回 null）；非审批节点跳过
        assertEquals(3, strategies.size());
        assertEquals("COUNTERSIGN_RATIO", strategies.get(0).getStrategy());
        assertEquals("task_1", strategies.get(0).getNodeKey());
        assertEquals(new java.math.BigDecimal("0.5").compareTo(strategies.get(0).getRatio()), 0);
        assertEquals("SINGLE", strategies.get(1).getStrategy());
        assertEquals("task_2", strategies.get(1).getNodeKey());
        assertEquals("SINGLE", strategies.get(2).getStrategy());
        assertEquals("task_3", strategies.get(2).getNodeKey());
    }

    @Test
    void buildNodeStrategiesShouldSendSingleForDynamicTypeWhenSpiPresent() {
        FlowableNodeConfig roleSingle = approvalNode("task_1");
        roleSingle.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_ROLE);
        roleSingle.setAssigneeValue("R1");
        FlowableNodeConfig multiLeaderSingle = approvalNode("task_2");
        multiLeaderSingle.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_MULTI_LEADER);
        multiLeaderSingle.setAssigneeValue("2");
        when(orgSpiProvider.getIfAvailable()).thenReturn(mock(FlowableOrgSpi.class));

        List<com.wkclz.flowable.client.bean.req.DeployNodeStrategy> strategies =
                service.buildNodeStrategies(List.of(roleSingle, multiLeaderSingle));

        // 动态类型（ROLE/MULTI_LEADER）在业务系统已实现 SPI 时可下发 SINGLE 单审批人策略
        assertEquals(2, strategies.size());
        assertEquals("SINGLE", strategies.get(0).getStrategy());
        assertEquals("task_1", strategies.get(0).getNodeKey());
        assertEquals("SINGLE", strategies.get(1).getStrategy());
        assertEquals("task_2", strategies.get(1).getNodeKey());
    }

    @Test
    void calculateAssigneeVariablesShouldBuildPrefixedVariables() {
        FlowableNodeConfig multi = approvalNode("task_1");
        multi.setApproveStrategy("OR_SIGN");
        multi.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        multi.setAssigneeValue("U1, U2 ,, U3");
        FlowableNodeConfig multiRole = approvalNode("task_2");
        multiRole.setApproveStrategy("COUNTERSIGN_ALL");
        multiRole.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_ROLE);
        FlowableNodeConfig single = approvalNode("task_3");
        single.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        single.setAssigneeValue("U5,U6");
        FlowableNodeConfig starter = approvalNode("task_4");
        starter.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_STARTER);
        FlowableNodeConfig noConfig = approvalNode("task_5");
        when(orgSpiProvider.getIfAvailable()).thenReturn(mock(FlowableOrgSpi.class));
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection()))
                .thenReturn(List.of(multi, multiRole, single, starter, noConfig));

        Map<String, Object> variables = service.calculateAssigneeVariables("flow_1", "U001");

        // 多实例注入列表（USER 拆分去空白，ROLE 配置值为空时占位空列表由引擎跳过）；
        // SINGLE 注入单值（多人取首个）；STARTER 为发起人
        assertEquals(4, variables.size());
        assertEquals(List.of("U1", "U2", "U3"), variables.get(FlowableConstants.ASSIGNEES_VAR_PREFIX + "task_1"));
        assertEquals(List.of(), variables.get(FlowableConstants.ASSIGNEES_VAR_PREFIX + "task_2"));
        assertEquals("U5", variables.get(FlowableConstants.ASSIGNEE_VAR_PREFIX + "task_3"));
        assertEquals("U001", variables.get(FlowableConstants.ASSIGNEE_VAR_PREFIX + "task_4"));
    }

    @Test
    void calculateAssigneeVariablesShouldResolveDynamicTypesBySpi() {
        FlowableNodeConfig roleMulti = approvalNode("task_1");
        roleMulti.setApproveStrategy("OR_SIGN");
        roleMulti.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_ROLE);
        roleMulti.setAssigneeValue("R1");
        FlowableNodeConfig deptSingle = approvalNode("task_2");
        deptSingle.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_DEPT);
        deptSingle.setAssigneeValue("D1");
        FlowableNodeConfig leaderSingle = approvalNode("task_3");
        leaderSingle.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_LEADER);
        FlowableNodeConfig multiLeader = approvalNode("task_4");
        multiLeader.setApproveStrategy("COUNTERSIGN_ALL");
        multiLeader.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_MULTI_LEADER);
        multiLeader.setAssigneeValue("2");
        FlowableNodeConfig roleSingle = approvalNode("task_5");
        roleSingle.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_ROLE);
        roleSingle.setAssigneeValue("R2");
        FlowableNodeConfig scriptMulti = approvalNode("task_6");
        scriptMulti.setApproveStrategy("OR_SIGN");
        scriptMulti.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_SCRIPT);
        scriptMulti.setAssigneeValue("fun_1");
        FlowableNodeConfig scriptBlank = approvalNode("task_7");
        scriptBlank.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_SCRIPT);

        FlowableOrgSpi spi = mock(FlowableOrgSpi.class);
        when(spi.getRoleUsers("R1")).thenReturn(List.of("U1", "U2"));
        when(spi.getDeptUsers("D1")).thenReturn(null);
        when(spi.getLeaderChain("U001", 1)).thenReturn(List.of("U9"));
        when(spi.getLeaderChain("U001", 2)).thenReturn(List.of("U9", "U8"));
        when(spi.getRoleUsers("R2")).thenReturn(List.of("U5", "U6"));
        when(spi.resolveScriptUsers(eq("fun_1"), any(ScriptAssigneeContext.class))).thenReturn(List.of("U3"));
        when(orgSpiProvider.getIfAvailable()).thenReturn(spi);
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection()))
                .thenReturn(List.of(roleMulti, deptSingle, leaderSingle, multiLeader, roleSingle, scriptMulti, scriptBlank));

        Map<String, Object> variables = service.calculateAssigneeVariables("flow_1", "U001");

        // ROLE/DEPT/LEADER/MULTI_LEADER/SCRIPT 经 SPI 动态解析（SPI 返回 null 兜底空集合）；
        // 单审批人动态节点多人取首个，解析为空跳过注入
        assertEquals(5, variables.size());
        assertEquals(List.of("U1", "U2"), variables.get(FlowableConstants.ASSIGNEES_VAR_PREFIX + "task_1"));
        assertEquals("U9", variables.get(FlowableConstants.ASSIGNEE_VAR_PREFIX + "task_3"));
        assertEquals(List.of("U9", "U8"), variables.get(FlowableConstants.ASSIGNEES_VAR_PREFIX + "task_4"));
        assertEquals("U5", variables.get(FlowableConstants.ASSIGNEE_VAR_PREFIX + "task_5"));
        assertEquals(List.of("U3"), variables.get(FlowableConstants.ASSIGNEES_VAR_PREFIX + "task_6"));
        // 脚本解析上下文回传流程/节点/发起人
        ArgumentCaptor<ScriptAssigneeContext> contextCaptor = ArgumentCaptor.forClass(ScriptAssigneeContext.class);
        verify(spi).resolveScriptUsers(eq("fun_1"), contextCaptor.capture());
        assertEquals("flow_1", contextCaptor.getValue().getProcessCode());
        assertEquals("task_6", contextCaptor.getValue().getNodeKey());
        assertEquals("U001", contextCaptor.getValue().getStartUserId());
    }

    @Test
    void calculateAssigneeVariablesShouldThrowWhenSpiMissing() {
        FlowableNodeConfig roleNode = approvalNode("task_1");
        roleNode.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_ROLE);
        roleNode.setAssigneeValue("R1");
        when(orgSpiProvider.getIfAvailable()).thenReturn(null);
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(roleNode));

        // 动态类型在业务系统未实现 FlowableOrgSpi 时中断发起并提示"暂不支持"
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001"));
        assertTrue(ex.getMessage().contains("暂不支持按角色解析审批人"));
    }

    @Test
    void calculateAssigneeVariablesShouldThrowSpiMissingForDynamicTypes() {
        FlowableNodeConfig deptNode = approvalNode("task_1");
        deptNode.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_DEPT);
        deptNode.setAssigneeValue("D1");
        FlowableNodeConfig leaderNode = approvalNode("task_2");
        leaderNode.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_LEADER);
        FlowableNodeConfig multiLeaderNode = approvalNode("task_3");
        multiLeaderNode.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_MULTI_LEADER);
        multiLeaderNode.setAssigneeValue("2");
        FlowableNodeConfig scriptNode = approvalNode("task_4");
        scriptNode.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_SCRIPT);
        scriptNode.setAssigneeValue("fun_1");
        when(orgSpiProvider.getIfAvailable()).thenReturn(null);
        // 连续四次调用分别命中 DEPT/LEADER/MULTI_LEADER/SCRIPT 节点
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection()))
                .thenReturn(List.of(deptNode), List.of(leaderNode), List.of(multiLeaderNode), List.of(scriptNode));

        ValidationException deptEx = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001"));
        assertTrue(deptEx.getMessage().contains("暂不支持按部门解析审批人"));
        ValidationException leaderEx = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001"));
        assertTrue(leaderEx.getMessage().contains("暂不支持按直属上级解析审批人"));
        ValidationException multiLeaderEx = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001"));
        assertTrue(multiLeaderEx.getMessage().contains("暂不支持按连续多级主管解析审批人"));
        ValidationException scriptEx = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001"));
        assertTrue(scriptEx.getMessage().contains("暂不支持按脚本解析审批人"));
    }

    @Test
    void calculateAssigneeVariablesShouldApplyToAdminStrategy() {
        FlowableNodeConfig toAdminMulti = approvalNode("task_1");
        toAdminMulti.setApproveStrategy("COUNTERSIGN_ALL");
        toAdminMulti.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        toAdminMulti.setEmptyAssigneeStrategy(FlowableConstants.EMPTY_ASSIGNEE_STRATEGY_TO_ADMIN);
        FlowableNodeConfig toAdminSingle = approvalNode("task_2");
        toAdminSingle.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_ROLE);
        toAdminSingle.setEmptyAssigneeStrategy(FlowableConstants.EMPTY_ASSIGNEE_STRATEGY_TO_ADMIN);

        FlowableOrgSpi spi = mock(FlowableOrgSpi.class);
        when(spi.getAdminUsers()).thenReturn(List.of("A1", "A2"));
        when(orgSpiProvider.getIfAvailable()).thenReturn(spi);
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection()))
                .thenReturn(List.of(toAdminMulti, toAdminSingle));

        Map<String, Object> variables = service.calculateAssigneeVariables("flow_1", "U001");

        // 空审批人转管理员：多实例注入管理员集合，单审批人取首个
        assertEquals(2, variables.size());
        assertEquals(List.of("A1", "A2"), variables.get(FlowableConstants.ASSIGNEES_VAR_PREFIX + "task_1"));
        assertEquals("A1", variables.get(FlowableConstants.ASSIGNEE_VAR_PREFIX + "task_2"));
    }

    @Test
    void calculateAssigneeVariablesShouldFallbackSkipWhenAdminsEmpty() {
        FlowableNodeConfig node = approvalNode("task_1");
        node.setApproveStrategy("COUNTERSIGN_ALL");
        node.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_ROLE);
        node.setEmptyAssigneeStrategy(FlowableConstants.EMPTY_ASSIGNEE_STRATEGY_TO_ADMIN);
        FlowableOrgSpi spi = mock(FlowableOrgSpi.class);
        when(spi.getAdminUsers()).thenReturn(null);
        when(orgSpiProvider.getIfAvailable()).thenReturn(spi);
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(node));

        // 管理员为空回退跳过：多实例注入空列表由引擎跳过节点
        Map<String, Object> variables = service.calculateAssigneeVariables("flow_1", "U001");
        assertEquals(List.of(), variables.get(FlowableConstants.ASSIGNEES_VAR_PREFIX + "task_1"));
    }

    @Test
    void calculateAssigneeVariablesShouldThrowWhenToAdminSpiMissing() {
        FlowableNodeConfig node = approvalNode("task_1");
        node.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        node.setEmptyAssigneeStrategy(FlowableConstants.EMPTY_ASSIGNEE_STRATEGY_TO_ADMIN);
        when(orgSpiProvider.getIfAvailable()).thenReturn(null);
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(node));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001"));
        assertTrue(ex.getMessage().contains("暂不支持转管理员策略"));
    }

    @Test
    void calculateAssigneeVariablesShouldThrowWhenSuspendStrategy() {
        FlowableNodeConfig node = approvalNode("task_1");
        node.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        node.setEmptyAssigneeStrategy(FlowableConstants.EMPTY_ASSIGNEE_STRATEGY_SUSPEND);
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(node));

        // 空审批人挂起策略：中断发起并提示人工处理
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001"));
        assertTrue(ex.getMessage().contains("审批人为空，已按挂起策略中断"));
    }

    @Test
    void calculateAssigneeVariablesShouldThrowWhenMultiLeaderLevelInvalid() {
        FlowableNodeConfig node = approvalNode("task_1");
        node.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_MULTI_LEADER);
        node.setAssigneeValue("abc");
        when(orgSpiProvider.getIfAvailable()).thenReturn(mock(FlowableOrgSpi.class));
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(node));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001"));
        assertTrue(ex.getMessage().contains("级数配置非法"));
    }

    @Test
    void calculateAssigneeVariablesShouldThrowWhenMultiLeaderLevelNull() {
        FlowableNodeConfig node = approvalNode("task_1");
        node.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_MULTI_LEADER);
        when(orgSpiProvider.getIfAvailable()).thenReturn(mock(FlowableOrgSpi.class));
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(node));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001"));
        assertTrue(ex.getMessage().contains("级数配置非法"));
    }

    @Test
    void calculateAssigneeVariablesShouldSkipStarterWhenBlank() {
        // STARTER/LEADER 发起人为空且非审批节点（CC）均不产生变量
        FlowableNodeConfig starter = approvalNode("task_1");
        starter.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_STARTER);
        FlowableNodeConfig leader = approvalNode("task_2");
        leader.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_LEADER);
        FlowableNodeConfig cc = node(3L, "flow_1", 1, "cc_1", "抄送", NodeType.CC.name(), 2);
        when(orgSpiProvider.getIfAvailable()).thenReturn(mock(FlowableOrgSpi.class));
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(starter, leader, cc));

        Map<String, Object> variables = service.calculateAssigneeVariables("flow_1", null);

        assertTrue(variables.isEmpty());
    }

    @Test
    void calculateAssigneeVariablesShouldInjectCleanedListForMultiInstanceSelfSelect() {
        // 自选命中多实例节点：注入清洗后列表；assigneeType 配置 ROLE 且 SPI 未实现，
        // 若走节点配置解析会抛"暂不支持"，不抛即证明自选节点跳过配置解析与空审批人策略
        FlowableNodeConfig multi = approvalNode("task_1");
        multi.setApproveStrategy("OR_SIGN");
        multi.setAllowSelfSelect(1);
        multi.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_ROLE);
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(multi));

        Map<String, Object> variables = service.calculateAssigneeVariables("flow_1", "U001",
                Map.of("task_1", List.of(" U1 ", "", "U2", "U1 ")));

        // 自选列表清洗（trim/去空白/按序去重）后注入 assignees_<nodeKey>
        assertEquals(List.of("U1", "U2"), variables.get(FlowableConstants.ASSIGNEES_VAR_PREFIX + "task_1"));
        assertEquals(1, variables.size());
    }

    @Test
    void calculateAssigneeVariablesShouldInjectFirstForSingleSelfSelect() {
        // SINGLE 自选节点：单人直接注入，多人取首个并告警
        FlowableNodeConfig singleOne = approvalNode("task_1");
        singleOne.setAllowSelfSelect(1);
        FlowableNodeConfig singleMulti = approvalNode("task_2");
        singleMulti.setAllowSelfSelect(1);
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(singleOne, singleMulti));

        Map<String, Object> variables = service.calculateAssigneeVariables("flow_1", "U001",
                Map.of("task_1", List.of("U1"), "task_2", List.of("U5", "U6")));

        assertEquals("U1", variables.get(FlowableConstants.ASSIGNEE_VAR_PREFIX + "task_1"));
        assertEquals("U5", variables.get(FlowableConstants.ASSIGNEE_VAR_PREFIX + "task_2"));
        assertEquals(2, variables.size());
    }

    @Test
    void calculateAssigneeVariablesShouldResolveByConfigWhenSelfSelectMapEmpty() {
        // 空自选 map 直接返回不校验：允许自选的节点仍按节点配置解析
        FlowableNodeConfig node = approvalNode("task_1");
        node.setAllowSelfSelect(1);
        node.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        node.setAssigneeValue("U5");
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(node));

        Map<String, Object> variables = service.calculateAssigneeVariables("flow_1", "U001", Map.of());

        assertEquals("U5", variables.get(FlowableConstants.ASSIGNEE_VAR_PREFIX + "task_1"));
        assertEquals(1, variables.size());
    }

    @Test
    void calculateAssigneeVariablesShouldApplyEmptyStrategyWhenSelfSelectAllowedButUnspecified() {
        // task_1 允许自选但发起时未指定：仍按节点配置解析，解析为空走挂起策略中断；
        // task_2 已指定自选，保证"map 非空但部分节点未指定"场景下未指定节点仍走配置解析
        FlowableNodeConfig unspecified = approvalNode("task_1");
        unspecified.setAllowSelfSelect(1);
        unspecified.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        unspecified.setEmptyAssigneeStrategy(FlowableConstants.EMPTY_ASSIGNEE_STRATEGY_SUSPEND);
        FlowableNodeConfig specified = approvalNode("task_2");
        specified.setAllowSelfSelect(1);
        specified.setAssigneeType(FlowableConstants.ASSIGNEE_TYPE_USER);
        specified.setAssigneeValue("U9");
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(unspecified, specified));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001", Map.of("task_2", List.of("U1"))));
        assertTrue(ex.getMessage().contains("审批人为空，已按挂起策略中断"));
    }

    @Test
    void calculateAssigneeVariablesShouldThrowWhenSelfSelectNodeNotAllowed() {
        // 节点存在但 allowSelfSelect != 1：异常消息取节点名
        FlowableNodeConfig node = approvalNode("task_1");
        node.setNodeName("部门审批");
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(node));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001", Map.of("task_1", List.of("U1"))));
        assertTrue(ex.getMessage().contains("节点[部门审批]不允许发起人自选审批人"));
    }

    @Test
    void calculateAssigneeVariablesShouldThrowWhenSelfSelectKeyMissingOrNotApproval() {
        FlowableNodeConfig approval = approvalNode("task_1");
        approval.setAllowSelfSelect(1);
        FlowableNodeConfig cc = node(2L, "flow_1", 1, "cc_1", "抄送", NodeType.CC.name(), 1);
        // 第一次调用：key 不存在于最新已发布版本；第二次调用：key 为抄送节点（非 APPROVAL）
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection()))
                .thenReturn(List.of(approval), List.of(approval, cc));

        // key 不存在：异常消息回退取 nodeKey 本身
        ValidationException missingEx = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001", Map.of("task_x", List.of("U1"))));
        assertTrue(missingEx.getMessage().contains("节点[task_x]不允许发起人自选审批人"));
        // 非 APPROVAL 节点不在审批节点集合内，同样拒绝
        ValidationException ccEx = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001", Map.of("cc_1", List.of("U1"))));
        assertTrue(ccEx.getMessage().contains("节点[cc_1]不允许发起人自选审批人"));
    }

    @Test
    void calculateAssigneeVariablesShouldThrowWhenSelfSelectListBlankAfterClean() {
        FlowableNodeConfig node = approvalNode("task_1");
        node.setAllowSelfSelect(1);
        node.setNodeName("部门审批");
        when(mapper.selectLatestPublishedByProcessCodes(anyCollection())).thenReturn(List.of(node));

        // 全空白项清洗后为空
        ValidationException blankEx = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001", Map.of("task_1", List.of("  ", ""))));
        assertTrue(blankEx.getMessage().contains("节点[部门审批]自选审批人不能为空"));
        // null 列表清洗后同样为空
        Map<String, List<String>> nullList = new java.util.HashMap<>();
        nullList.put("task_1", null);
        ValidationException nullEx = assertThrows(ValidationException.class,
                () -> service.calculateAssigneeVariables("flow_1", "U001", nullList));
        assertTrue(nullEx.getMessage().contains("节点[部门审批]自选审批人不能为空"));
    }

    @Test
    void buildNodeStrategiesShouldSendSingleForSelfSelectNodeWithoutAssignee() {
        // 自选节点（allowSelfSelect=1）无静态审批人也下发 SINGLE，保证发起注入的审批人变量生效；
        // 未允许自选且无静态审批人的节点仍跳过
        FlowableNodeConfig selfSelect = approvalNode("task_1");
        selfSelect.setAllowSelfSelect(1);
        FlowableNodeConfig notSelfSelect = approvalNode("task_2");
        notSelfSelect.setAllowSelfSelect(0);

        List<DeployNodeStrategy> strategies = service.buildNodeStrategies(List.of(selfSelect, notSelfSelect));

        assertEquals(1, strategies.size());
        assertEquals("task_1", strategies.get(0).getNodeKey());
        assertEquals("SINGLE", strategies.get(0).getStrategy());
    }

    private FlowableNodeConfig approvalNode(String nodeKey) {
        return node(1L, "flow_1", 1, nodeKey, "审批", NodeType.APPROVAL.name(), 0);
    }
}
