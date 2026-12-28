# micro-flowable 模块开发指南

## 模块概述

micro-flowable 是 sh-microapp 微应用集合中的流程引擎对接模块，作为 sh-flowable-server 的业务侧对接壳，提供流程设计管理、流程发起与审批流转、异常监控能力。

- **GroupId**: `com.wkclz.microapp`
- **ArtifactId**: `micro-flowable`
- **API 前缀**: `/micro-flowable`
- **外部依赖**: `com.wkclz.flowable:sh-flowable-client:1.0.0-SNAPSHOT`

## 架构设计

```
micro-flowable（业务侧）
  ├── 本地 10 张表（分类 1 + 设计态 3（流程主表/版本表/节点配置） + 业务态 2 + 抄送 1 + 通知 1 + 异常 1 + 回调配置 1）
  ├── 管理端：流程 CRUD / 部署 / 版本历史 / 节点配置 / 透传查询 / 回调配置
  ├── 业务端：申请 / 待办已办 / 8 种审批动作（含加签/减签） / 实例历史 / 审批意见
  └── 异常监控：AOP 拦截 client 调用 + 落库 + 查询/标记
        ↓ sh-flowable-client（HttpExchange 声明式 HTTP）
sh-flowable-server（独立部署，内嵌 Flowable 8.0.0）
```

## 目录结构

```
src/main/java/com/wkclz/micro/flowable/
├── FlowableAutoConfig.java              # 自动配置（@ComponentScan + @MapperScan）
├── aspect/
│   └── FlowableClientAspect.java        # AOP 切面：client 调用异常拦截落库
├── bean/
│   ├── constant/
│   │   └── FlowableConstants.java       # 模块常量（业务编码前缀 apply_/flow_/flow_cat_、空审批人占位符/策略、审批人类型、HTTP 回调签名头/Content-Type）
│   ├── dto/
│   │   ├── ScriptAssigneeContext.java         # 脚本审批人解析上下文（SPI 入参）
│   │   ├── FlowableProcessEndContext.java     # 流程结束回调上下文（applyId/applyCode/procInsId/designCode/businessType/businessSummary/businessData/startUserId/status）
│   │   ├── FlowableNodeTransitionContext.java # 节点流转回调上下文（流程结束上下文字段 + nodeKey/nodeName/action）
│   │   └── FlowableNotifyContext.java         # 消息通知上下文（applyId/applyCode/procInsId/processCode/processName/businessType/businessSummary/startUserId/nodeKey/nodeName/toUserCodes）
│   ├── entity/                          # 10 个实体（extends BaseEntity）
│   ├── enums/                           # 9 个枚举（@Getter + desc 风格，含 CallbackEventType 回调事件订阅类型）
│   ├── req/                             # 28 个请求 Bean
│   └── resp/                            # 15 个响应 Bean
├── config/
│   ├── FlowableErrorLogProperties.java  # 异常日志配置
│   └── FlowableNotifyProperties.java    # 消息通知配置（总开关/催办频控间隔/标题内容模板/ext-url，字段初始化值与 @Value 默认值一致）
├── mapper/                              # 10 个 Mapper 接口
├── rest/
│   ├── Route.java                       # 路由常量（56 个端点）
│   ├── ProcessRest.java                 # 管理端-流程管理（8 端点，主表+版本表模型）
│   ├── NodeConfigRest.java              # 管理端-节点配置（3 端点）
│   ├── ProcessDefPassthroughRest.java   # 管理端-透传查询（5 端点，命名对齐 SDK ProcessDef*）
│   ├── CallbackConfigRest.java          # 管理端-回调配置（4 端点，流程级/节点级 HTTP 回调 CRUD）
│   ├── ApplyRest.java                   # 业务端-申请（6 端点，发起/提交成功后挂接抄送检测与新待办提醒）
│   ├── FlowableTaskRest.java            # 业务端-任务审批（13 端点，通过/驳回/转办/委派/加签成功后挂接抄送检测与新待办提醒，催办）
│   ├── CcRest.java                      # 业务端-我的抄送（3 端点，强制当前用户）
│   ├── InstanceHistoryRest.java         # 业务端-实例历史（6 端点）
│   ├── ErrorLogRest.java               # 异常监控（3 端点）
│   └── FlowableCategoryRest.java       # 管理端-流程分类（5 端点）
├── service/
│   ├── FlowableProcessService.java
│   ├── FlowableProcessVersionService.java
│   ├── FlowableNodeConfigService.java
│   ├── FlowableApplyService.java
│   ├── FlowableApprovalService.java
│   ├── FlowableCcService.java          # 抄送检测与记录生成（动作后置检测 + 幂等 + 降级）
│   ├── FlowableCcRecordService.java    # 抄送记录单表服务（分页/详情/幂等查询/已读标记）
│   ├── FlowableCallbackConfigService.java # HTTP 回调配置服务（管理端 CRUD 与校验 + 推送用启用配置查询）
│   ├── FlowableCallbackService.java    # 业务回调分发（组装上下文 + 遍历 SPI 多实现 + 全量 try-catch 降级落 error_log）
│   ├── FlowableNotifyService.java      # 待办提醒检测与催办（动作后置检测 activeTaskList + 幂等过滤 + SPI 单实现注入 + 全量降级；催办发起人校验/活动任务/逐人频控/分组发送/冲突转更新）
│   ├── FlowableErrorLogService.java
│   └── FlowableCategoryService.java
├── api/
│   └── FlowableMsgNotifySpi.java        # 消息通知默认实现（消息中心：实现 FlowableNotifySpi，经 FlowableAutoConfig @Bean + @ConditionalOnMissingBean 注册，模板渲染占位符后调 MsgApi.sentMsg）
└── spi/
    ├── FlowableOrgSpi.java              # 组织架构 SPI（业务系统实现：角色成员/部门成员/主管链/管理员/脚本解析）
    ├── FlowableCallbackSpi.java         # 业务回调 SPI（业务系统实现：onProcessEnd 流程结束回调 + onNodeTransition 节点流转回调，default 空实现可选）
    ├── FlowableNotifySpi.java           # 消息通知 SPI（业务系统实现：onTodoCreated 新待办提醒 + onUrge 催办通知，均 default 空实现）
    └── FlowableHttpCallbackSpi.java     # 内置 HTTP 回调 SPI 实现（@Component 实现 FlowableCallbackSpi：读启用配置按 event_type/节点范围过滤 POST 业务方 REST，secret 非空带签名头）

src/main/resources/
├── mapper/                              # 9 个 MyBatis XML
└── sql/
    ├── micro-flowable-callback-ddl.sql  # HTTP 回调配置建表脚本（flowable_callback_config，需用户执行建表）
    └── micro-flowable-notify-ddl.sql    # 通知记录建表脚本（flowable_notify_record，需用户执行建表）
```

## API 端点清单

### 管理端 - 流程管理（ProcessRest）

> 主表 + 版本表模型（对齐 micro-dag）：一条流程一行主表，版本表一行一个版本；
> 草稿版本号 = 最大已占用版本号 + 1（初始草稿 = 1），发布仅翻转状态（DRAFT → DEPLOYED）并回写 deployId/procDefId 到本版本行。

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-flowable/admin/process/page` | 1.流程-分页查询（一条流程一条记录，聚合最新版本号/状态） |
| GET | `/micro-flowable/admin/process/info` | 2.流程-详情（主表+指定版本，缺省草稿优先、无草稿取最新已发布） |
| POST | `/micro-flowable/admin/process/create` | 3.流程-创建（主表+初始草稿版本行） |
| POST | `/micro-flowable/admin/process/update` | 4.流程-保存（主表字段走 version 乐观锁，草稿走 draftRowVersion 乐观锁；无草稿时从最新已发布版本继承） |
| POST | `/micro-flowable/admin/process/remove` | 5.流程-删除（级联版本行+节点配置） |
| POST | `/micro-flowable/admin/process/deploy` | 6.流程-部署（仅草稿；成功后状态翻转并回写部署信息） |
| POST | `/micro-flowable/admin/process/version/remove` | 7.流程-版本删除（单版本引擎部署删除 + 本地对应版本行置 DISABLED） |
| GET | `/micro-flowable/admin/process/version/list` | 8.流程-版本历史（按版本号降序） |

### 管理端 - 节点配置（NodeConfigRest）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-flowable/admin/node/list` | 1.节点配置-列表（processCode+processVersion，缺省草稿优先） |
| GET | `/micro-flowable/admin/node/info` | 2.节点配置-详情 |
| POST | `/micro-flowable/admin/node/update` | 3.节点配置-修改 |

### 管理端 - 流程分类（FlowableCategoryRest）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-flowable/admin/category/page` | 1.分类-分页查询 |
| GET | `/micro-flowable/admin/category/list` | 2.分类-下拉列表 |
| POST | `/micro-flowable/admin/category/create` | 3.分类-创建 |
| POST | `/micro-flowable/admin/category/update` | 4.分类-修改 |
| POST | `/micro-flowable/admin/category/remove` | 5.分类-删除 |

### 管理端 - 透传查询（ProcessDefPassthroughRest）

> 命名对齐 SDK Resp 类 ProcessDef*（proc-def）；SDK 引擎术语（ProcessDefinitionClient/getDefinition/definitionKey/procDefId）不改。

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-flowable/admin/proc-def/page` | 1.流程定义-分页查询 |
| GET | `/micro-flowable/admin/proc-def/info` | 2.流程定义-详情 |
| GET | `/micro-flowable/admin/proc-def/list` | 3.流程定义-列表 |
| GET | `/micro-flowable/admin/deploy/page` | 4.部署记录-分页查询 |
| POST | `/micro-flowable/admin/deploy/remove` | 5.部署记录-删除 |

### 管理端 - 回调配置（CallbackConfigRest）

> 流程级（nodeKey 空）/节点级多组 HTTP 回调配置，一行一组回调，事件订阅 ALL/PROCESS_END/NODE_TRANSITION；推送过滤矩阵与签名语义见开发注意事项 21。

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-flowable/callback/page` | 1.回调配置-分页查询（processCode 必填，nodeKey/eventType/enabled 可选过滤） |
| POST | `/micro-flowable/callback/create` | 2.回调配置-新增（eventType 缺省 ALL，enabled 缺省启用；节点级配置不支持订阅 PROCESS_END） |
| POST | `/micro-flowable/callback/update` | 3.回调配置-修改（全字段更新，nodeKey/callbackSecret 传空可清空（节点级改回流程级）；version 乐观锁） |
| POST | `/micro-flowable/callback/remove` | 4.回调配置-删除（逻辑删除，RemoveReq.id） |

### 业务端 - 申请（ApplyRest）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/micro-flowable/apply/create` | 1.流程申请-发起 |
| GET | `/micro-flowable/apply/page` | 2.流程申请-我的申请 |
| GET | `/micro-flowable/apply/info` | 3.流程申请-详情 |
| GET | `/micro-flowable/apply/node/list` | 6.流程申请-自选节点列表（designCode 入参，返回最新已发布版本 APPROVAL 节点的 nodeKey/nodeName/allowSelfSelect，供发起页渲染自选审批人选择器） |

### 业务端 - 任务审批（FlowableTaskRest）

> 13 个端点（含加签/减签）；通过/驳回成功后挂接抄送检测。

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-flowable/task/todo/page` | 1.任务审批-待办分页查询 |
| GET | `/micro-flowable/task/done/page` | 2.任务审批-已办分页查询 |
| GET | `/micro-flowable/task/info` | 3.任务审批-详情 |
| POST | `/micro-flowable/task/complete` | 4.任务审批-通过 |
| POST | `/micro-flowable/task/claim` | 5.任务审批-认领 |
| POST | `/micro-flowable/task/unclaim` | 6.任务审批-取消认领 |
| POST | `/micro-flowable/task/reject` | 8.任务审批-驳回 |
| POST | `/micro-flowable/task/transfer` | 9.任务审批-转办 |
| POST | `/micro-flowable/task/delegate` | 10.任务审批-委派 |
| GET | `/micro-flowable/approval/list` | 7.任务审批-意见时间线 |
| POST | `/micro-flowable/task/add-sign` | 11.任务审批-加签（BEFORE=前加签被加签人先审/AFTER=后加签被加签人后审） |
| POST | `/micro-flowable/task/remove-sign` | 12.任务审批-减签（移除已加签且未审批的人，仅加签发起人可操作） |
| POST | `/micro-flowable/task/urge` | 13.任务审批-催办（发起人对运行实例当前活动任务审批人发送催办通知，同一实例同一审批人默认 30 分钟内仅一次） |

### 业务端 - 我的抄送（CcRest）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-flowable/cc/page` | 1.我的抄送-分页查询（强制当前用户；readFlag/keyword 过滤，JOIN 回填流程名称/摘要/发起人/申请状态） |
| GET | `/micro-flowable/cc/info` | 2.我的抄送-详情（读取详情并标记已读；仅本人记录可读，已读重复读取幂等） |
| POST | `/micro-flowable/cc/read` | 3.我的抄送-标记已读（id/ids 二选一，仅本人未读记录生效，返回更新行数） |

### 业务端 - 实例历史（InstanceHistoryRest）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-flowable/instance/page` | 1.流程实例-分页查询 |
| GET | `/micro-flowable/instance/info` | 2.流程实例-详情 |
| POST | `/micro-flowable/instance/withdraw` | 6.流程实例-撤回 |
| GET | `/micro-flowable/history/instance/page` | 3.历史实例-分页查询 |
| GET | `/micro-flowable/history/task/page` | 4.历史任务-分页查询 |
| GET | `/micro-flowable/history/activity/list` | 5.历史活动-列表 |

### 异常监控（ErrorLogRest）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-flowable/error/page` | 1.异常日志-分页查询 |
| GET | `/micro-flowable/error/info` | 2.异常日志-详情 |
| POST | `/micro-flowable/error/handle` | 3.异常日志-标记处理 |

## 配置项

```yaml
sh:
  flowable:
    # client 连接配置（FlowableClientProperties）
    server-url: http://sh-flowable-server-svc:8080
    connect-timeout: 5000
    read-timeout: 30000
    # 异常日志配置（FlowableErrorLogProperties）
    error-log:
      enabled: true        # 是否启用异常日志落库
      include-stack: true  # 是否记录异常堆栈
    # 消息通知配置（FlowableNotifyProperties）
    notify:
      enabled: 1                          # 总开关（默认 1，0 完全跳过提醒与催办）
      urge-interval-minutes: 30           # 催办频控间隔（分钟，默认 30）
      todo-title: 您有新的审批待办
      todo-content: "{processName}：{businessSummary}，当前节点 {nodeName}，请及时处理"
      urge-title: 审批催办提醒
      urge-content: "您在 {processName} 的待办被催办，当前节点 {nodeName}，请尽快处理"
      ext-url:                            # 消息跳转链接模板，占位符 {procInsId}，默认空
```

## 部署配置清单

- 业务应用侧 ConfigMap：`sh.flowable.server-url=http://sh-flowable-server-svc:8080`（集群内 Service DNS；未配置将回退 localhost:8080 并在启动日志输出 WARN）
- flowable-server 侧 ConfigMap：`iam.session.white-list=/**`（一期集群内不鉴权；二期恢复：与业务应用对齐 secret-key 与会话 Redis 后改回细粒度白名单）
- 服务不对外暴露：勿为 sh-flowable-server 创建 Ingress

## 数据库表

| 表名 | 说明 |
|------|------|
| `flowable_category` | 流程分类 |
| `flowable_process` | 流程主表（一条流程一行，process_name 唯一持有处） |
| `flowable_process_version` | 流程版本表（一行一个版本，XML 快照 + deployId/procDefId 回写本行） |
| `flowable_node_config` | 节点配置（按 process_code + process_version 挂载，随版本快照） |
| `flowable_apply` | 流程申请单（业务态） |
| `flowable_approval` | 审批意见（业务态） |
| `flowable_cc_record` | 抄送记录（业务态，(proc_ins_id, node_key, cc_user) 唯一，含已读状态） |
| `flowable_error_log` | 异常日志 |
| `flowable_callback_config` | 流程 HTTP 回调配置（流程级/节点级多组回调，(process_code, node_key, callback_url, deleted) 唯一） |
| `flowable_notify_record` | 通知记录（TODO 待办提醒/URGE 催办，(proc_ins_id, node_key, user_code, notify_type) 唯一） |

建表脚本：`src/main/resources/sql/micro-flowable-cc-ddl.sql`（历史表 DDL 脚本执行后已按惯例随提交删除，表结构见各故事文档）；回调配置表建表脚本 `src/main/resources/sql/micro-flowable-callback-ddl.sql`、通知记录表建表脚本 `src/main/resources/sql/micro-flowable-notify-ddl.sql`（需用户执行建表）；节点配置表缺列升级脚本 `src/main/resources/sql/micro-flowable-node-config-alter.sql`（approve_strategy/approve_ratio/allow_self_select/form_fields/order_num，执行前先对照 SHOW COLUMNS 跳过已存在的列）

## 依赖关系

- **sh-flowable-client**（`com.wkclz.flowable:sh-flowable-client:1.0.0-SNAPSHOT`）：5 个 HttpExchange 客户端（`@ImportHttpServices` 声明式注册，纯传输层声明，不含消费方语义）
- **micro-msg**：消息通知默认实现（FlowableMsgNotifySpi 经 MsgApi 发送站内消息）
- **flowable-bpmn-model / flowable-bpmn-converter**（8.0.0）：BPMN XML 解析（设计上传时提取节点）
- **hutool-all**（经 sh-tool 传递依赖，版本由 sh-bom 管理）：HTTP 回调推送（HttpRequest）与 HMAC-SHA256 签名（HMac）
- **sh-framework**：BaseEntity / BaseService / BaseMapper / R / PageData 等基础能力

## 开发注意事项

1. **透传端点**：运行态数据（定义/实例/任务/历史）全部实时透传 sh-flowable-server，不在本地缓存
2. **审批意见**：所有审批动作（通过/驳回/转办/委派/认领/撤回/加签/减签）均记录到本地 `flowable_approval` 表
3. **异常拦截**：`FlowableClientAspect` 切面统一拦截 5 个 client 接口调用（`execution(* com.wkclz.flowable.client.flowable.*Client.*(..))`），失败/异常时落库 `flowable_error_log` 并抛出业务异常；Rest 层直接注入 `FlowableClient` 裸调；ErrorType 由切面按约定推导（GET → QUERY_ERROR；POST 且方法名 start 前缀 → START_ERROR；deploy、remove 前缀 → DEPLOY_ERROR；其余 POST → APPROVE_ERROR），新增 client 方法零标注自动归类，破坏约定时调整 `resolveErrorType` 规则；落库时按入参类型自动提取关联字段（InstanceIdReq/InstanceWithdrawReq/ProcessTerminateReq/ProcInsIdsReq/HistoryPageReq → procInsId，TaskIdReq/TaskCompleteReq/TaskRejectReq/TaskTransferReq/TaskDelegateReq → taskId），并按 procInsId 反查申请单回填 applyId，分页可按 proc_ins_id/发生时间区间过滤；`sh.flowable.error-log.enabled` 为落库总开关（0 完全不落库），`include-stack` 仅控堆栈记录
4. **BPMN 解析**：保存（创建/修改）时先归一化 process id/name 为 processCode/processName（仅改名未重传 XML 时同步回写草稿 XML 的 process name），再解析 XML 自动生成节点配置；更新时仅 XML 变更才解析，并按 nodeKey 对 (processCode, processVersion) 差量同步（事务内 insertBatch + updateByIdSelective + deleteByIds，保留人工审批配置），解析失败不阻塞保存（归一化校验失败会阻塞保存）。元素映射（`FlowableNodeConfigService#resolveNodeType`）：StartEvent→START、UserTask→APPROVAL、SendTask→CC、Gateway→GATEWAY、EndEvent→END、其他活动（Service/Script/BusinessRule/Receive/Manual/Task/CallActivity）→SERVICE、子流程/中间事件等→OTHER；连线（sequenceFlow）不生成节点行，其条件并入 GATEWAY 行
5. **网关条件**：`flowable_node_config.condition_expr` 存网关出边条件 JSON（`{"flow_id_1":"${amount>1000}"}`，按 XML 文档顺序，无条件出边不进 JSON）；仅 GATEWAY 行有值，随 XML 解析更新（非人工配置字段，人工不可编辑）；XML 移除条件后差量同步以空串清除（updateByIdSelective 不写 null）；前端约定 null/空串均视为无条件
6. **乐观锁**：更新操作必须传 `version` 字段；流程保存为双乐观锁——主表字段（名称/分类）走主表 `version`，草稿内容（XML/formKey）走草稿版本行乐观锁 `draftRowVersion`；部署回写/版本停用校验更新行数，冲突即抛业务异常
7. **process_version vs version**：`process_version` 是业务版本号（草稿 = 最大已占用版本号 + 1，初始 = 1；发布仅翻转状态 DRAFT→DEPLOYED，不做重挂；DISABLED 为版本删除后标记），`version` 是乐观锁字段，注意区分
8. **部署并发防护**：部署接口按 processCode 加流程级 RedisLock 串行（快速失败），防并发重复部署在引擎产生多余版本；仅草稿行（status=DRAFT）可部署；部署回写前校验引擎返回 deployId/procDefId 缺失即抛异常，回写走乐观锁（冲突即抛），保证部署失败后本地状态一致
9. **流程分类**：`flowable_process.category` 存分类编码（`flowable_category.category_code`）；流程分页经 SQL LEFT JOIN 直接返回 `categoryName`，详情按编码单查回填；部署时经 `FlowableProcessService.normalizeCategory` 将分类编码写入 BPMN `definitions targetNamespace`（引擎 `ProcessDefinition.category` 固定取自该属性，`DeploymentBuilder.category` 仅写部署表），并经 `ProcessDeployReq.category` 透传部署分类，保证定义查询/分类过滤与流程分类一致；仅改写部署副本不回写版本表，分类为空时保持原命名空间
10. **版本删除**：POST /admin/process/version/remove 按单版本删除：仅 DEPLOYED 版本行可删（DRAFT/DISABLED 拒绝），按版本行 deployId 删除引擎部署，本地版本行置 DISABLED（XML 快照保留不删行，乐观锁冲突即抛）；入参 cascade 可选：false（默认，保留已完结历史，该版本存在运行实例时引擎拒绝）/ true（级联删除运行实例与全部历史）；透传 /admin/deploy/remove 语义
11. **依赖注入**：统一使用 `@Resource`，禁止 `@Autowired`
12. **共享方法**：`FlowableApplyService.selectByProcInsId`/`updateStatusByProcInsId`（按 procInsId 查询/更新申请单状态，乐观锁）、`FlowableApplyService.selectByProcInsIdWithProcess`/`selectByProcInsIdsWithProcess`（JOIN 流程表回填流程名称）、`FlowableNodeConfigService.selectByProcessCodeAndVersion`/`groupByProcessCode`（按 processCode+processVersion 查询/分组节点配置，运行态回填走最新已发布版本）、`FlowableProcessService.selectByProcessCode`、`FlowableProcessVersionService.selectDraft`/`selectLatestPublished`/`nextDraftVersion`（草稿/最新已发布/下一草稿版本号）供 Rest 层复用，避免在 Rest 层内联拼查询
13. **常量**：业务编码前缀（`apply_`/`flow_`/`flow_cat_`）、部署锁键前缀、空审批人占位符（`-`）与空审批人策略（SKIP/TO_ADMIN/SUSPEND）、审批人类型（USER/ROLE/DEPT/STARTER/LEADER/MULTI_LEADER/SCRIPT）统一引用 `FlowableConstants`，禁止散落字面量
14. **待办/已办过滤**：业务端 `task/todo/page` 与 `task/done/page` 均固定按当前登录用户过滤（Rest 层强制覆盖 assignee，忽略外部传参），防越权查看他人任务；管理端透传查询不受影响
15. **节点审批策略**：`flowable_node_config.approve_strategy`（SINGLE/COUNTERSIGN_ALL/COUNTERSIGN_RATIO/OR_SIGN/SEQUENTIAL，空=SINGLE）+ `approve_ratio`（0~1，仅 COUNTERSIGN_RATIO）；部署时 `buildNodeStrategies` 按草稿版本节点配置组装策略经 `ProcessDeployReq.nodeStrategies` 下发，sh-flowable-server `MultiInstanceRewriter` 改写部署副本 BPMN（多实例 + 完成条件表达式，仅改副本不回写版本表）；发起时 `calculateAssigneeVariables` 按最新已发布版本解析审批人并注入引擎变量——多实例节点 `assignees_<nodeKey>` 列表、SINGLE 节点 `assignee_<nodeKey>` 单值（多人取首个），变量名与部署改写表达式配对；待办行回填投票状态（voteDone/voteTotal）与同节点剩余审批人（coAssignees），依次审批由顺序多实例按集合顺序逐个产生待办
16. **组织架构 SPI（审批人动态解析）**：角色成员/部门成员/主管链/管理员/脚本解析由业务系统提供——业务系统实现 `com.wkclz.micro.flowable.spi.FlowableOrgSpi`（`getRoleUsers(roleCode)`/`getDeptUsers(deptCode)`/`getLeaderChain(userCode, levels)`/`getAdminUsers()`/`resolveScriptUsers(scriptValue, ScriptAssigneeContext)`）并注册为 Spring Bean；发起时按节点配置动态解析：ROLE=角色成员、DEPT=部门成员、LEADER=发起人直属上级（levels=1）、MULTI_LEADER=发起人连续 n 级主管（assigneeValue 存级数正整数，非法抛业务异常）、SCRIPT=脚本解析（assigneeValue 为脚本标识/内容，语法与安全约束由业务系统定义保证，SPI 返回审批人集合）；SPI 未实现时动态类型解析抛 ValidationException 提示"暂不支持按xx解析审批人，业务系统未实现 FlowableOrgSpi"，中断发起；SPI 已实现时动态类型 SINGLE 节点下发单审批人策略；配置值/发起人为空时告警返回空集合（进入空审批人策略处理），SPI 返回 null 兜底空集合
17. **空审批人策略**：`flowable_node_config.empty_assignee_strategy`（SKIP=跳过（默认）/TO_ADMIN=转管理员/SUSPEND=挂起，DDL ALTER 3.3 脚本，NOT NULL DEFAULT 'SKIP'）；发起解析审批人为空时统一应用（静态类型 USER/STARTER 同样生效）：SKIP 注入空列表由引擎跳过节点；TO_ADMIN 经 SPI `getAdminUsers()` 转管理员（SPI 未实现抛"暂不支持转管理员策略"，管理员为空回退跳过）；SUSPEND 抛 ValidationException 提示"节点[xx]审批人为空，已按挂起策略中断"中断发起；管理端 /admin/node/update 可维护该字段（合法值校验），版本复制继承该字段
18. **发起人自选审批人**：`flowable_node_config.allow_self_select`（0=否默认/1=是，管理端 /admin/node/update 维护、版本复制继承）；ApplyCreateReq/ApplySubmitReq 可携带 nodeAssignees（nodeKey → userIds），仅对 allowSelfSelect=1 的 APPROVAL 节点生效——发起时指定人跳过节点配置解析与空审批人策略直接注入（多实例 assignees_ 列表、SINGLE 取首个并告警），未指定节点仍按 assigneeType 解析并走空审批人策略；非法 nodeKey/非自选节点/空列表严格校验抛 ValidationException；部署时自选节点始终下发策略（多实例下发自身策略、其余 SINGLE）保证 assignee_(s)_ 变量生效；业务端 GET /apply/node/list（designCode 入参）返回最新已发布版本 APPROVAL 节点的 nodeKey/nodeName/allowSelfSelect，供发起页渲染自选审批人选择器
19. **抄送体系**：引擎无节点事件回调，抄送采用业务侧动作后置检测——`FlowableCcService.detectAndRecord(procInsId)` 在发起（apply/create、apply/submit）、通过（task/complete）、驳回（task/reject）成功后调用（Rest 层动作方法内，detectAndRecord 内部全量 try-catch 降级，任何失败仅 log.error 不影响主流程）；经 HistoryClient.activityList 筛 endTime 为空的未完成活动，按 activityId（=BPMN nodeKey）匹配最新已发布版本 CC 节点配置（运行态回填沿用模块"最新已发布版本"约定，processVersion 取自节点配置行），抄送目标复用 `FlowableNodeConfigService.resolveAssignees`（包内可见，与发起审批人变量注入共用同一解析链）——CC 空目标直接跳过不套用空审批人策略（SUSPEND/TO_ADMIN 语义不适用于抄送），解析异常 log.error 降级跳过该节点；(proc_ins_id, node_key, cc_user) 幂等：生成前查已有记录过滤 + 批内去重 + 唯一索引 uk_proc_node_user 兜底并发（DuplicateKeyException 转逐条写入跳过已存在）；"我的抄送" GET /cc/page Rest 层强制覆盖 ccUser=当前登录用户（对齐 todo/done 防越权），POST /cc/read id/ids 二选一校验、markRead SQL 带 read_flag=0 + cc_user 条件保证仅本人未读记录生效（幂等可重复提交）；管理端不新增端点，CC 节点抄送人复用 assigneeType/assigneeValue 经 /admin/node/update 维护
20. **业务回调 SPI**：流程结束/节点流转的业务回调由业务系统实现 `com.wkclz.micro.flowable.spi.FlowableCallbackSpi`（onProcessEnd 流程结束回调 + onNodeTransition 节点流转回调，后者 default 空实现可选实现）并注册 Spring Bean，支持 0..n 个实现各自按上下文 businessType 过滤消费，模块内未实现/无匹配时 no-op；回调分发经 `FlowableCallbackService`（组装 FlowableProcessEndContext/FlowableNodeTransitionContext 上下文 + 遍历 SPI + 全量 try-catch 降级），挂接点：task/complete 状态同步成功后触发 onProcessEnd（APPROVED）、instance/withdraw 状态同步后触发 onProcessEnd（WITHDRAWN）、task/complete 与 task/reject 成功后触发 onNodeTransition（APPROVE/REJECT，apply 经 selectByProcInsId 查询为 null 跳过）；SPI 回调异常落 flowable_error_log 兜底（errorType=CALLBACK_ERROR、clientMethod=SPI 类名、requestData=上下文 JSON、handleStatus=PENDING），落库失败仅 log.error，不影响审批主流程；REJECTED/TERMINATED 当前无状态同步点（域 3.3 待开发），SPI 按状态值透传，后续同步点接入即生效
21. **HTTP 回调配置**：`flowable_callback_config` 流程级（node_key 空）/节点级多组 HTTP 回调配置（event_type ALL/PROCESS_END/NODE_TRANSITION、callback_url/callback_secret/enabled，唯一索引 uk_process_node_url(process_code, node_key, callback_url, deleted)）；管理端 /callback/page /create /update /remove 维护，写入校验：callbackUrl 必须 http/https 前缀且含 host、processCode 必填、eventType 合法枚举、节点级配置禁订阅 PROCESS_END、nodeKey 须存在于该流程任一版本节点配置；update 全字段更新——nodeKey 传空可清空（节点级改回流程级），签名密钥掩码协议：分页 SQL 层脱敏（有值固定返回 ******，null/空串原样）、提交 null/空串=清空、含 *=不变更（掩码原样提交）、明文=覆盖；推送用 selectEnabledByProcessCode 与 update 内 selectById 走通用 Mapper 返回真实密钥，eventType 缺省 ALL、enabled 缺省保持原值，version 乐观锁冲突即抛，remove 逻辑删除；内置 SPI `FlowableHttpCallbackSpi`（@Component 实现 FlowableCallbackSpi）经 `FlowableCallbackConfigService.selectEnabledByProcessCode` 读启用配置推送：POST JSON body=回调上下文原样，超时连接 5s/读取 10s（一期常量）；过滤矩阵——流程结束推流程级行 event_type∈(ALL, PROCESS_END)，节点流转推流程级 + nodeKey 匹配节点级的 ALL/NODE_TRANSITION（非法 eventType 不推送）；secret 非空带签名头 X-Callback-Timestamp（毫秒时间戳）+ X-Callback-Sign（HMAC-SHA256(secret, timestamp + "." + body)，hex 小写，hutool HMac）；非 2xx/请求异常抛业务异常由 FlowableCallbackService 统一落 flowable_error_log（CALLBACK_ERROR）继续下一组，不做自动重试；无启用配置静默跳过；需用户执行 DDL 脚本 `micro-flowable-callback-ddl.sql` 建表
22. **加签/减签**：加签/减签状态存于引擎任务本地变量（add_sign_type/add_sign_original/add_sign_queue/add_sign_by），不落本地表、不改 BPMN；BEFORE=被加签人按队列依次先审（耗尽后任务回原审批人，不流转），AFTER=发起即视为原审批人通过（队列耗尽任务自动完成流转）；complete 拦截——任务存在待处理加签时不流转、按队列逐人切换受理人，reject/transfer/delegate 存在待处理加签时拒绝；减签仅加签发起人可操作（server 按 add_sign_by 校验），仅可移除已加签且未审批的人；task/todo/page 查询 OR 匹配 add_sign_by=当前用户（前/后加签发起人待办可见以便减签）；task/info 运行中任务回填 signType/signQueue/signOriginal/signBy 供前端渲染；多实例（会签/依次）节点加签仅作用于当前任务实例，不动态扩缩 assignees_ 集合
23. **消息通知 SPI（基础层）**：`FlowableNotifySpi`（onTodoCreated 新待办提醒 + onUrge 催办，均 default 空实现）由业务系统实现自定义通知渠道，未实现时默认 `FlowableMsgNotifySpi`（api 包，经 FlowableAutoConfig @Bean + @ConditionalOnMissingBean 注册，业务系统注册自定义 SPI Bean 时自动退位）经 micro-msg MsgApi 发送站内信，标题/内容/ext-url 按 `sh.flowable.notify.*` 模板渲染占位符（{processName}/{businessSummary}/{nodeName}/{startUserId}，ext-url 仅 {procInsId}，模板空传 null）；SPI 异常透传由上层通知服务全量降级，toUserCodes 空/null 跳过不发送；通知落库 `flowable_notify_record`（notify_type=TODO/URGE，唯一索引 uk_proc_node_user_type 兜底幂等与频控并发，Mapper 提供 selectByProcInsIdAndTypeAndUsers 批量幂等查询与 selectLatestUrge 频控查询）；需用户执行 DDL 脚本 `micro-flowable-notify-ddl.sql` 建表；检测服务 `FlowableNotifyService.detectAndNotify` 已落地——发起（apply/create、apply/submit）、通过（task/complete）、驳回（task/reject）、转办（task/transfer）、委派（task/delegate）、加签（task/add-sign）动作成功后（Rest 层，抄送检测之后）调用：申请单经 selectByProcInsIdWithProcess 一次查询（回填流程名称，不存在跳过），`sh.flowable.notify.enabled=0` 完全跳过，TaskClient.activeTaskList 查活动任务（data 空兜底空列表），assignee 非空目标按 nodeKey 分组（同人同节点去重，nodeKey 空统一空串），(proc_ins_id, node_key, user_code, TODO) 幂等过滤后逐组调 SPI（发送失败降级不落库继续下一组），成功逐条落库（DuplicateKeyException 跳过），整体全量 try-catch 降级；催办端点 POST /task/urge（`FlowableNotifyService.urge`）——校验链：总开关关闭抛"消息通知未开启"→ 申请单不存在抛 → status 非 RUNNING 或引擎无活动任务（两道防线）抛"流程已结束"→ 仅发起人（startUserId=当前用户）可催办；活动任务 assignee 目标按 nodeKey 分组，逐人经 selectLatestUrge 频控（距最近一次催办 < urge-interval-minutes 跳过该人，全部被频控抛"催办过于频繁，请 X 分钟后再试"（X=最早可催办剩余分钟，向上取整最小 1），部分被频控仅催办其余人），逐组调 SPI onUrge（组级失败降级继续下一组，不计数），发送成功落 URGE 记录并计催办人数——超间隔重复催办撞唯一索引转 updateNotifyTime 按 id 刷新通知时间（重置频控窗口，旁路记录不走乐观锁，update_time 由 DB ON UPDATE 维护），无可刷新记录（如历史记录已逻辑删除仍占索引）时降级跳过（通知已送达仍计入催办人数），返回实际催办人数
24. **创建指定流程编码**：POST /admin/process/create 请求 `ProcessUploadReq.processCode` 可选——非空时 trim 后校验格式（`ProcessRest.PROCESS_CODE_PATTERN`：字母开头，仅字母/数字/下划线/中划线，1~64 位，该编码同时作为 BPMN process id）与唯一性（`selectByProcessCode`）后采用；空白保持 `RedisIdGenerator` 按 `flow_` 前缀自动生成，行为不变；sh-flow-ui 设计器新建模式提供「流程编码」输入框（不填自动生成），列表页右上角入口文案为「新增流程设计」

## 验证示例资产

长流程验证示例（"一次部署、多轮发起"，覆盖排他网关条件分支/会签/或签/依次审批/动态审批人解析/加签减签/转办委派/催办/抄送/驳回撤回等场景）：

- BPMN 示例流程：[docs/demo/flowable/demo-expense.bpmn20.xml](../docs/demo/flowable/demo-expense.bpmn20.xml)（11 节点，nodeKey 固定，可直接导入设计器或经 /admin/process/create 上传）
- REST 验证脚本：[docs/demo/flowable/flowable-demo-verify.sh](../docs/demo/flowable/flowable-demo-verify.sh)（按 prepare/run_a/run_b/run_c/run_d/report 阶段编排，环境变量配置 BASE_URL 与多用户身份）
- 场景验证文档（含 FlowableOrgSpi 演示实现、节点场景矩阵、预期结果与排查表）：[docs/stories/流程引擎/030-长流程验证示例.md](../docs/stories/流程引擎/030-长流程验证示例.md)

## OA/HR 功能对照与规划

> 评估基线：以钉钉/飞书/泛微/致远等主流 OA 及 HR 系统的通用审批能力为基准，共 8 大域 60 项功能点。评估详情见 `.trae/specs/assess-flowable-oa-hr-workflows/spec.md`。
> 用户故事：按优化点拆分的用户故事集见 [docs/stories/流程引擎/README.md](../docs/stories/流程引擎/README.md)（28 个故事覆盖全部 60 项功能，含完成进度）。
> 图例：✅ 已实现｜🟡 部分实现｜❌ 未实现

### 功能清单与完成度对照

#### 域 1：流程建模（设计态）

| # | 功能 | 重要度 | 状态 | 现状说明 |
|---|------|--------|------|----------|
| 1.1 | 可视化流程设计器 | P0 | ✅ | 图形化设计器已落地（sh-flow-ui：bpmn-js Modeler 画布 + 属性面板 + XML 源码 tab + BPMN 模板，路由 /micro-flow/designer）；画布保存走设计接口并自动差量同步节点配置 |
| 1.2 | BPMN 导入/导出 | P2 | ✅ | 设计上传 BPMN XML 创建/修改；解析节点自动生成节点配置 |
| 1.3 | 流程版本管理 | P0 | ✅ | 主表+版本表模型（process_version 草稿顺延、deployId/procDefId 回写版本行）、版本历史端点、version/remove 按版本删除（cascade 可选，本地置 DISABLED 保留快照） |
| 1.4 | 流程分类管理 | P1 | ✅ | flowable_category 全套 CRUD + 部署时写入定义 category |
| 1.5 | 条件分支（排他网关） | P0 | 🟡 | GATEWAY 类型已识别；画布可配置排他网关出边条件（写入 BPMN conditionExpression，保存后解析入 condition_expr 回显）；结构化条件（字段/操作符/阈值/目标分支）配置待开发 |
| 1.6 | 并行分支（并行网关） | P1 | ❌ | 未建模，无并行网关配置支持 |
| 1.7 | 会签 | P0 | ✅ | node_config 增加 approveStrategy（COUNTERSIGN_ALL/COUNTERSIGN_RATIO）+ approveRatio；部署时 server 侧按策略改写部署副本 BPMN 多实例（完成条件表达式）；发起时注入 assignees_nodeKey 审批人集合变量 |
| 1.8 | 或签 | P0 | ✅ | approveStrategy=OR_SIGN，完成条件 nrOfCompletedInstances >= 1，任一人通过即流转 |
| 1.9 | 依次审批 | P1 | ✅ | approveStrategy=SEQUENTIAL，顺序多实例（isSequential=true），引擎按审批人集合顺序逐个产生待办 |
| 1.10 | 节点表单字段权限 | P1 | 🟡 | flowable_node_config.form_fields JSON 字段已预留；无表单字段定义来源与前端渲染约定 |
| 1.11 | 空审批人策略 | P1 | ✅ | empty_assignee_strategy（SKIP 跳过（默认）/TO_ADMIN 转管理员（SPI getAdminUsers）/SUSPEND 挂起中断发起），发起解析为空时统一应用；管理端节点配置可维护 |

#### 域 2：审批人解析

| # | 功能 | 重要度 | 状态 | 现状说明 |
|---|------|--------|------|----------|
| 2.1 | 指定用户 | P0 | ✅ | assigneeType=USER + assigneeValue；发起时注入 assignee_nodeKey 单值变量并改写 flowable:assignee 表达式，运行时自动分配（多人配置取首个） |
| 2.2 | 按角色 | P0 | ✅ | assigneeType=ROLE；发起时经 FlowableOrgSpi.getRoleUsers 解析角色成员为用户集合，SPI 未实现时发起提示"暂不支持" |
| 2.3 | 按部门 | P0 | ✅ | assigneeType=DEPT；发起时经 FlowableOrgSpi.getDeptUsers 解析部门成员为用户集合，SPI 未实现时发起提示"暂不支持" |
| 2.4 | 发起人本人 | P1 | ✅ | assigneeType=STARTER；发起时注入 assignee_nodeKey=发起人并改写 flowable:assignee 表达式 |
| 2.5 | 直属上级 | P0 | ✅ | assigneeType=LEADER；发起时经 FlowableOrgSpi.getLeaderChain(startUserId, 1) 解析直属上级 |
| 2.6 | 连续多级主管 | P1 | ✅ | assigneeType=MULTI_LEADER（assigneeValue 存级数正整数）；发起时经 FlowableOrgSpi.getLeaderChain(startUserId, n) 解析连续 n 级主管链 |
| 2.7 | 发起人自选 | P1 | ✅ | node_config.allow_self_select 开关（管理端 /admin/node/update 维护、版本复制继承）；ApplyCreateReq/ApplySubmitReq 增加 nodeAssignees（nodeKey → userIds）；发起时指定人对允许自选节点直接注入（多实例 assignees_ 列表/SINGLE 取首个并告警），未指定节点仍按配置解析；非法 nodeKey/非自选节点/空列表严格校验抛 ValidationException；部署时自选节点始终下发策略保证注入变量生效；业务端 GET /apply/node/list 供发起页渲染自选审批人选择器 |
| 2.8 | 脚本/规则解析 | P2 | ✅ | assigneeType=SCRIPT（assigneeValue 存脚本标识/内容）；发起时经 FlowableOrgSpi.resolveScriptUsers 解析，脚本语法/执行环境/安全约束由业务系统定义保证 |

#### 域 3：审批操作（业务态）

| # | 功能 | 重要度 | 状态 | 现状说明 |
|---|------|--------|------|----------|
| 3.1 | 通过 | P0 | ✅ | task/complete + 意见记录 |
| 3.2 | 驳回 | P0 | ✅ | task/reject，支持 targetNodeKey 驳回到指定节点 |
| 3.3 | 拒绝（终止） | P0 | 🟡 | ApplyStatus 有 REJECTED/TERMINATED；独立"拒绝终止"动作待确认（reject 到 END 或 terminate） |
| 3.4 | 转办 | P0 | ✅ | task/transfer |
| 3.5 | 委派 | P1 | ✅ | task/delegate |
| 3.6 | 加签（前/后） | P1 | ✅ | task/add-sign（前/后加签，队列顺序审批） |
| 3.7 | 减签 | P2 | ✅ | task/remove-sign（仅加签发起人、仅未审批者） |
| 3.8 | 认领/取消认领 | P1 | ✅ | task/claim、task/unclaim |
| 3.9 | 撤回（发起人） | P0 | ✅ | instance/withdraw，状态同步 WITHDRAWN |
| 3.10 | 取回（审批人） | P2 | ❌ | 无 recall 接口 |
| 3.11 | 抄送 | P0 | ✅ | flowable_cc_record 抄送记录表 + CC 节点流转生成记录（发起/通过/驳回动作后置检测，审批人解析链复用、空目标跳过、幂等去重、失败降级）；管理端复用节点配置 assigneeType/assigneeValue 维护抄送人 |
| 3.12 | 审批意见 | P0 | ✅ | flowable_approval 表 + /approval/list 时间线，8 类动作全记录（含加签/减签） |
| 3.13 | 附件 | P2 | ❌ | 无审批附件（可复用 micro-fileos，未接入） |

#### 域 4：待办与通知

| # | 功能 | 重要度 | 状态 | 现状说明 |
|---|------|--------|------|----------|
| 4.1 | 待办列表 | P0 | ✅ | task/todo/page |
| 4.2 | 已办列表 | P0 | ✅ | task/done/page |
| 4.3 | 我的申请 | P0 | ✅ | apply/page |
| 4.4 | 我的抄送 | P1 | ✅ | GET /cc/page 强制当前用户分页（readFlag/keyword 过滤，JOIN 回填流程名称/摘要/发起人/申请状态），POST /cc/read id/ids 批量已读（仅本人未读记录，幂等） |
| 4.5 | 待办消息提醒 | P0 | ✅ | 动作后置检测 + FlowableNotifySpi（默认 micro-msg 站内信）+ TODO 记录幂等（story 013） |
| 4.6 | 催办 | P1 | ✅ | POST /task/urge：发起人催办当前活动任务审批人，逐人频控（默认 30 分钟），URGE 记录 + 冲突转刷新 |
| 4.7 | 超时自动处理 | P2 | ❌ | 无定时任务/超时策略 |
| 4.8 | 审批代理/委托规则 | P2 | ❌ | 无委托规则表与解析 |

#### 域 5：表单体系

| # | 功能 | 重要度 | 状态 | 现状说明 |
|---|------|--------|------|----------|
| 5.1 | 动态表单定义 | P1 | ❌ | 无表单定义实体（businessData 为自由 JSON） |
| 5.2 | 表单设计器 | P2 | ❌ | 无（可结合 micro-form 评估复用） |
| 5.3 | 业务表单扩展 | P0 | ✅ | flowable_apply.businessData JSON 承载业务数据，businessType/businessSummary 关联业务 |
| 5.4 | 表单数据快照 | P1 | 🟡 | businessData 随申请落库即快照；节点级快照/差异留痕未做 |

#### 域 6：流程查询与监控

| # | 功能 | 重要度 | 状态 | 现状说明 |
|---|------|--------|------|----------|
| 6.1 | 实例查询 | P0 | ✅ | instance/page、instance/info |
| 6.2 | 审批历史 | P0 | ✅ | history/instance/page、history/task/page、history/activity/list |
| 6.3 | 流程图进度高亮 | P1 | 🟡 | history/activity 数据齐备（前端可算高亮）；BPMN XML 获取/预览端点未见 |
| 6.4 | 审批效率统计 | P2 | ❌ | 无统计端点（本地 approval/apply 表可支撑） |
| 6.5 | 管理员干预 | P1 | ❌ | 无全部实例视角、无强制终止/跳转端点 |
| 6.6 | 异常监控 | P1 | ✅ | FlowableClientAspect + flowable_error_log + 3 端点 |

#### 域 7：业务集成

| # | 功能 | 重要度 | 状态 | 现状说明 |
|---|------|--------|------|----------|
| 7.1 | 业务回调（流程结束） | P0 | ✅ | FlowableCallbackSpi.onProcessEnd（status 透传 APPROVED/REJECTED/TERMINATED/WITHDRAWN）+ FlowableProcessEndContext；挂接状态同步点：task/complete 流程结束 APPROVED、instance/withdraw WITHDRAWN；回调失败全量降级落 flowable_error_log（CALLBACK_ERROR/PENDING）不影响主流程；REJECTED/TERMINATED 待 3.3 状态同步点接入即生效；支持界面配置 HTTP 回调（内置 FlowableHttpCallbackSpi 读 flowable_callback_config），业务系统亦可实现 SPI 自定义消费 |
| 7.2 | 业务回调（节点流转） | P1 | ✅ | FlowableCallbackSpi.onNodeTransition（default 可选实现）+ FlowableNodeTransitionContext（nodeKey/nodeName/action）；task/complete、task/reject 成功后触发（action=APPROVE/REJECT）；无实现或 businessType 不匹配时 no-op；支持界面配置 HTTP 回调（内置 FlowableHttpCallbackSpi 读 flowable_callback_config），业务系统亦可实现 SPI 自定义消费 |
| 7.3 | 业务单据关联 | P0 | ✅ | apply.businessType + businessData + businessSummary；procInsId 双向查询 |
| 7.4 | 消息通知集成 | P1 | ✅ | FlowableNotifySpi（业务系统可自定义渠道）+ 默认 FlowableMsgNotifySpi 经 micro-msg 发送站内信（新待办提醒/催办） |
| 7.5 | 组织架构集成 | P0 | ✅ | FlowableOrgSpi SPI 链路闭环：组织数据（角色/部门/主管链）由业务系统提供（可桥接 sh-iam），动态审批人类型经 SPI 解析 |
| 7.6 | 多租户 | P1 | 🟡 | 本地 6 表含 tenantCode 字段；引擎侧（server）租户隔离未确认 |

#### 域 8：HR 专项场景

| # | 功能 | 重要度 | 状态 | 现状说明 |
|---|------|--------|------|----------|
| 8.1 | 人事审批模板（请假/加班/出差） | P1 | ❌ | 无模板库 |
| 8.2 | 按数值条件分级审批 | P0 | ❌ | 依赖 1.5 条件分支可视化后可用 |
| 8.3 | 按发起人归属路由 | P1 | ❌ | 依赖的 2.5/2.6 上级解析已就绪（FlowableOrgSpi SPI），归属路由配置待开发 |
| 8.4 | 模板库 | P2 | ❌ | 无 |

#### 完成度汇总

| 域 | 功能点 | ✅ | 🟡 | ❌ | 完成率 |
|----|--------|----|----|----|--------|
| 1 流程建模 | 11 | 9 | 2 | 1 | 82% |
| 2 审批人解析 | 8 | 8 | 0 | 0 | 100% |
| 3 审批操作 | 13 | 10 | 1 | 2 | 77% |
| 4 待办与通知 | 8 | 6 | 0 | 2 | 75% |
| 5 表单体系 | 4 | 1 | 2 | 1 | 25% |
| 6 查询与监控 | 6 | 3 | 2 | 1 | 50% |
| 7 业务集成 | 6 | 5 | 1 | 0 | 92% |
| 8 HR 专项 | 4 | 0 | 0 | 4 | 0% |
| **合计** | **60** | **42** | **8** | **10** | **~70%（按 P0 权重约 75%）** |

**结论**：当前已覆盖"单审批人线性审批"主链路（设计→部署→发起→待办→通过/驳回/转办/委派→历史），达到最小闭环；审批人解析域已全量闭环（动态解析经 FlowableOrgSpi SPI，发起人自选 2.7 见 story 009）；业务回调 SPI 已闭环（流程结束/节点流转回调经 FlowableCallbackSpi，见 story 011）。距离支撑 OA/HR 常规审批，主要缺口集中在 2 个方向：

1. **取回/管理员干预**（3.10/6.5）—— 审批韧性操作，P1
2. **HR 专项**（域 8 全部）—— 人事审批模板库/按数值分级审批等，P2

### 完善路线图（供后续 spec 立项）

#### 批次 A：审批主链路补强（P0，先行）

- [x] A1: 节点审批策略（会签/或签/依次审批）—— node_config 增加 approveStrategy 字段（SINGLE/COUNTERSIGN_ALL/COUNTERSIGN_RATIO/OR_SIGN/SEQUENTIAL）；server 侧部署时按策略改写 BPMN multiInstance；业务端待办/已办适配多人任务
- [x] A2: 审批人动态解析 —— assigneeType 扩展 LEADER/MULTI_LEADER/SCRIPT，新增 FlowableOrgSpi SPI（getRoleUsers/getDeptUsers/getLeaderChain/getAdminUsers/resolveScriptUsers，组织数据与脚本解析由业务系统提供，可桥接 sh-iam）；ROLE/DEPT/LEADER/MULTI_LEADER/SCRIPT 发起时经 SPI 解析闭环，SPI 未实现时发起提示"暂不支持"；空审批人策略（empty_assignee_strategy：跳过/转管理员/挂起）；发起人自选审批人已闭环（见 009：allow_self_select 开关 + 发起 Req nodeAssignees 覆盖注入 + /apply/node/list 端点）
- [x] A3: 抄送体系 —— 新增 flowable_cc_record 抄送记录表；发起/通过/驳回动作后置检测生成抄送（解析链复用 + 幂等 + 降级）；"我的抄送"端点 + 已读标记（见 story 010）
- [x] A4: 业务回调 SPI —— 定义 FlowableCallbackSpi（流程结束 APPROVED/REJECTED/TERMINATED/WITHDRAWN，可选节点流转回调）；复用 updateStatusByProcInsId 状态同步点调用；通知失败落 flowable_error_log 兜底（见 story 011）

#### 批次 B：审批体验（P1，批次 A 后）

- [x] B1: 加签/减签（前后加签，client + server + 业务端三层）（见 story 012）
- [x] B2: 待办消息提醒与催办（对接 micro-msg，催办接口 + 频控）
- [ ] B3: 条件分支管理端配置（GATEWAY 条件表达式可视化维护，替代手工改 BPMN）
- [ ] B4: 流程图进度（BPMN XML 预览端点 + 活动轨迹高亮数据接口）
- [ ] B5: 节点表单字段权限闭环（字段权限 JSON 定义规范 + 前端渲染约定）
- [ ] B6: 审批效率统计（按节点/人员耗时统计端点）
- [ ] B7: 管理员干预（全实例视角、强制终止、节点跳转）

#### 批次 C：进阶增强（P2，按需）

- [ ] C1: 并行分支支持
- [ ] C2: 取回已办（recall）
- [ ] C3: 超时自动处理（定时提醒/自动通过/自动转办，可配置；依赖 B2）
- [ ] C4: 审批代理规则（请假委托）
- [ ] C5: 动态表单定义与设计器（评估复用 micro-form）
- [ ] C6: 审批附件（接入 micro-fileos）
- [ ] C7: 人事审批模板库（请假/报销/采购/用章预置模板）
- [ ] C8: 引擎侧多租户隔离确认与收口

#### 依赖说明

- A2 依赖业务系统实现 FlowableOrgSpi SPI 提供组织数据（可桥接 sh-iam，未实现时动态审批人发起提示"暂不支持"）
- B2 依赖 micro-msg 模块；批次 A（A1/A2/A3/A4）已全部完成
- 批次 C 依赖对应批次 A/B 项完成（如 C3 依赖 B2，C5 依赖 B5）
