---
name: micro-flowable
description: 当需要操作 micro-flowable 模块时使用此技能 —— 对接 sh-flowable-server 的流程引擎业务侧模块。当用户需要实现流程设计/部署/节点配置、流程申请与草稿、待办已办审批（通过/驳回/转办/委派/认领）、实例撤回与历史查询、审批意见、AOP 异常监控，或修改 com.wkclz.micro.flowable 包下任何代码时触发。
---

# Micro-Flowable 模块

sh-flowable-server 的业务侧对接壳，提供流程设计管理、流程发起与审批流转、异常监控能力。运行态数据全部实时透传引擎，不在本地缓存。

## 适用场景

- 修改 `micro-flowable` 包（com.wkclz.micro.flowable）下任何 Java 文件
- 流程设计 CRUD / 部署 / 旧版本清理 / 节点配置
- 业务申请（发起/草稿）、待办已办、6 种审批动作、实例历史、审批意见
- 业务回调 SPI（FlowableCallbackSpi）的实现对接与调试
- 调试 client 异常拦截落库、BPMN 解析、分类归一化问题

## 架构概览

```
micro-flowable（业务侧）
  ├── 本地 7 张表（分类 1 + 设计态 3（流程主表/版本表/节点配置） + 业务态 2 + 异常 1）
  ├── 管理端：流程 CRUD / 部署 / 版本历史 / 节点配置 / 分类 / 透传查询
  ├── 业务端：申请 / 待办已办 / 审批动作 / 实例历史 / 审批意见
  └── 异常监控：FlowableClientAspect AOP 拦截 client 调用 + 落库 + 查询/标记
        ↓ sh-flowable-client（HttpExchange 声明式 HTTP，5 个 client）
sh-flowable-server（独立部署，内嵌 Flowable 8.0.0，不对外暴露 Ingress）
```

## 数据实体（7 个，建表脚本 src/main/resources/sql/micro-flowable-ddl.sql）

| 实体/表 | 说明 |
|------|------|
| FlowableCategory（flowable_category） | 流程分类 |
| FlowableProcess（flowable_process） | 流程主表（一条流程一行，process_name 唯一持有处） |
| FlowableProcessVersion（flowable_process_version） | 流程版本表（一行一个版本，XML 快照 + deployId/procDefId 回写本行） |
| FlowableNodeConfig（flowable_node_config） | 节点配置（按 process_code + process_version 挂载，随版本快照） |
| FlowableApply（flowable_apply） | 流程申请单（业务态） |
| FlowableApproval（flowable_approval） | 审批意见（业务态） |
| FlowableErrorLog（flowable_error_log） | client 调用异常日志 |

> 版本模型（对齐 micro-dag）：草稿版本号 = 最大已占用版本号 + 1（初始草稿 = 1），发布仅翻转状态（DRAFT → DEPLOYED）不做重挂；无草稿时保存从最新已发布版本继承 XML/formKey 与节点配置再应用修改；旧版本清理后本地版本行置 DISABLED（XML 快照保留）。

## REST API 端点（前缀 /micro-flowable，共 45 个）

### 管理端

| 端点 | 方法 | 说明 |
|------|------|------|
| `/admin/process/page` `/info` | GET | 流程分页（一条流程一条记录）/详情（缺省草稿优先、无草稿取最新已发布） |
| `/admin/process/create` `/update` `/remove` | POST | 流程创建（主表+草稿版本行）/保存（主表 version + 草稿 draftRowVersion 双乐观锁）/删除（级联版本与节点） |
| `/admin/process/deploy` | POST | 部署草稿（成功后状态翻转 DEPLOYED 并回写 deployId/procDefId 到版本行） |
| `/admin/process/remove-old-versions` | POST | 清理旧版本（引擎删除 + 本地对应版本行置 DISABLED；cascade=false 默认保留已完结历史 / true 级联删除运行实例与全部历史） |
| `/admin/process/version/list` | GET | 流程版本历史（按版本号降序，含草稿） |
| `/admin/node/list` `/info` | GET | 节点配置列表（processCode+processVersion，缺省草稿优先）/详情 |
| `/admin/node/update` | POST | 节点配置修改 |
| `/admin/category/page` `/list` | GET | 分类分页/下拉列表 |
| `/admin/category/create` `/update` `/remove` | POST | 分类创建/修改/删除 |
| `/admin/proc-def/page` `/info` `/list` | GET | 流程定义透传查询（实时查引擎，命名对齐 SDK ProcessDef*） |
| `/admin/deploy/page` | GET | 部署记录透传分页 |
| `/admin/deploy/remove` | POST | 删除部署记录（固定 cascade=true） |

### 业务端

| 端点 | 方法 | 说明 |
|------|------|------|
| `/apply/create` | POST | 申请发起（直接启动流程） |
| `/apply/create_draft` | POST | 存草稿（DRAFT 状态，不启动流程） |
| `/apply/submit` | POST | 草稿提交（仅草稿可提交，仅本人申请单） |
| `/apply/page` `/info` | GET | 我的申请分页/详情（回填当前节点/审批人） |
| `/apply/node/list` | GET | 自选节点列表（designCode 入参，返回最新已发布版本 APPROVAL 节点的 nodeKey/nodeName/allowSelfSelect，供发起页渲染自选审批人选择器） |
| `/task/todo/page` `/done/page` `/info` | GET | 待办/已办分页/任务详情 |
| `/task/complete` `/reject` | POST | 通过/驳回 |
| `/task/claim` `/unclaim` | POST | 认领/取消认领 |
| `/task/transfer` `/delegate` | POST | 转办/委派 |
| `/approval/list` | GET | 审批意见时间线 |
| `/instance/page` `/info` | GET | 流程实例透传分页/详情 |
| `/instance/withdraw` | POST | 撤回申请 |
| `/history/instance/page` `/task/page` `/activity/list` | GET | 历史实例/历史任务/历史活动透传查询 |

### 异常监控（ErrorLogRest）

| 端点 | 方法 | 说明 |
|------|------|------|
| `/error/page` `/info` | GET | 异常日志分页/详情 |
| `/error/handle` | POST | 标记处理 |

## 配置项（sh.flowable.*）

```yaml
sh:
  flowable:
    server-url: http://sh-flowable-server-svc:8080  # 未配置回退 localhost:8080 并 WARN
    connect-timeout: 5000
    read-timeout: 30000
    error-log:
      enabled: true        # 异常日志落库开关
      include-stack: true  # 是否记录异常堆栈
```

## 核心机制速记

- 透传端点：运行态数据（定义/实例/任务/历史）实时透传 sh-flowable-server，不在本地缓存
- 审批意见：所有审批动作（通过/驳回/转办/委派/认领/撤回）均记录到本地 flowable_approval 表
- 异常拦截：`FlowableClientAspect` 统一拦截 5 个 client 接口（`execution(* com.wkclz.flowable.client.flowable.*Client.*(..))`），失败/异常落库 flowable_error_log 并抛业务异常；ErrorType 按约定推导（GET → QUERY_ERROR；POST 且方法名 start 前缀 → START_ERROR；deploy、remove 前缀 → DEPLOY_ERROR；其余 POST → APPROVE_ERROR），新增 client 方法零标注自动归类
- BPMN 解析：保存时先归一化 process id/name 为 processCode/processName，再解析 XML 按 (processCode, processVersion) 自动生成节点配置；更新时仅 XML 变更才解析，按 nodeKey 差量同步（insertBatch + updateByIdSelective + deleteByIds，保留人工审批配置）；解析失败不阻塞保存，归一化校验失败会阻塞保存
- 流程分类：process.category 存分类编码；部署时经 normalizeCategory 将编码写入 BPMN `definitions targetNamespace`（引擎 ProcessDefinition.category 取自该属性）并透传部署分类，仅改写部署副本不回写版本表
- process_version vs version：process_version 是业务版本号（草稿顺延，发布翻转状态），version 是乐观锁字段，注意区分
- 节点审批策略：node_config.approve_strategy（SINGLE/COUNTERSIGN_ALL/COUNTERSIGN_RATIO/OR_SIGN/SEQUENTIAL，空=SINGLE）+ approve_ratio；部署时 buildNodeStrategies 经 ProcessDeployReq.nodeStrategies 下发，server 侧 MultiInstanceRewriter 改写部署副本 BPMN 多实例（仅改副本不回写版本表）；发起时 calculateAssigneeVariables 注入审批人变量（多实例 assignees_<nodeKey> 列表 / SINGLE assignee_<nodeKey> 单值，多人取首个）；待办行回填 voteDone/voteTotal 投票状态与 coAssignees 剩余审批人
- 组织架构 SPI：业务系统实现 `com.wkclz.micro.flowable.spi.FlowableOrgSpi`（getRoleUsers/getDeptUsers/getLeaderChain/getAdminUsers/resolveScriptUsers）并注册 Spring Bean；发起时动态解析 ROLE（角色成员）/DEPT（部门成员）/LEADER（直属上级，levels=1）/MULTI_LEADER（连续 n 级主管，assigneeValue 存级数正整数，非法抛异常）/SCRIPT（脚本解析，assigneeValue 为脚本标识/内容，语法与安全由业务系统定义保证）；SPI 未实现时动态类型发起中断并提示"暂不支持按xx解析审批人"；SPI 已实现时动态类型 SINGLE 节点下发单审批人策略
- 业务回调 SPI：业务系统实现 `com.wkclz.micro.flowable.spi.FlowableCallbackSpi`（onProcessEnd 流程结束回调 + onNodeTransition 节点流转回调，后者 default 空实现可选）并注册 Spring Bean，支持 0..n 个实现各自按上下文 businessType 过滤消费，未实现 no-op；触发时机：task/complete 状态同步成功后 onProcessEnd（APPROVED）、instance/withdraw 状态同步后 onProcessEnd（WITHDRAWN）、task/complete 与 task/reject 成功后 onNodeTransition（APPROVE/REJECT）；上下文 FlowableProcessEndContext（applyId/applyCode/procInsId/designCode/businessType/businessSummary/businessData/startUserId/status）与 FlowableNodeTransitionContext（+ nodeKey/nodeName/action）；FlowableCallbackService 分发，全量 try-catch 降级，SPI 异常落 flowable_error_log（CALLBACK_ERROR/PENDING）不影响审批主流程；REJECTED/TERMINATED 待 3.3 状态同步点接入即生效
- 空审批人策略：node_config.empty_assignee_strategy（SKIP 跳过（默认）/TO_ADMIN 转管理员/SUSPEND 挂起），发起解析审批人为空时统一应用（静态类型同样生效）；TO_ADMIN 经 SPI getAdminUsers 转管理员（管理员为空回退跳过），SUSPEND 中断发起并提示人工处理；管理端 /admin/node/update 可维护
- 发起人自选：node_config.allow_self_select（0=否默认/1=是，管理端 /admin/node/update 维护、版本复制继承）；ApplyCreateReq/ApplySubmitReq 可携带 nodeAssignees（nodeKey → userIds），仅对 allowSelfSelect=1 的 APPROVAL 节点生效——发起时指定人跳过节点配置解析与空审批人策略直接注入（多实例 assignees_ 列表、SINGLE 取首个并告警），未指定节点仍按 assigneeType 解析并走空审批人策略；非法 nodeKey/非自选节点/空列表严格校验抛 ValidationException；部署时自选节点始终下发策略（多实例下发自身策略、其余 SINGLE）保证注入变量生效；业务端 /apply/node/list（designCode 入参）返回最新已发布版本可自选节点，供发起页渲染自选审批人选择器
- HTTP 回调配置：flowable_callback_config 表（流程级 node_key 空 / 节点级多组，event_type ALL/PROCESS_END/NODE_TRANSITION，唯一索引 uk_process_node_url(process_code, node_key, callback_url, deleted)，建表脚本 sql/micro-flowable-callback-ddl.sql 需用户执行）；管理端 /callback/page /create /update /remove（校验：URL http/https 前缀且含 host、processCode 必填、节点级禁订阅 PROCESS_END、nodeKey 须存在于流程节点配置；update 全字段更新，nodeKey/secret 传空可清空 + version 乐观锁；remove 逻辑删除）；触发时机同业务回调 SPI（task/complete 与 instance/withdraw 状态同步、task/complete 与 task/reject 节点流转）；内置 FlowableHttpCallbackSpi（@Component 实现 FlowableCallbackSpi）读启用配置推送：流程结束推流程级行 ALL/PROCESS_END，节点流转推流程级 + nodeKey 匹配节点级 ALL/NODE_TRANSITION，POST JSON body=上下文原样，超时连接 5s/读取 10s（一期常量）；secret 非空带 X-Callback-Timestamp + X-Callback-Sign（HMAC-SHA256(secret, timestamp + "." + body) hex 小写）；失败抛业务异常落 flowable_error_log（CALLBACK_ERROR）继续下一组，不做自动重试，无启用配置静默跳过；前端入口：sh-flow-ui design/index.vue 列表行"回调配置"按钮 + NodePropsPanel.vue 审批节点回调配置区域（components/callbackConfig.vue 弹窗，nodeKey 下拉仅列 APPROVAL 节点、密钥脱敏、状态开关即改）

## 重要约束

1. **乐观锁**：更新操作必须传 `version` 字段
2. **依赖注入**：统一使用 `@Resource`，禁止 `@Autowired`
3. **常量**：业务编码前缀（`apply_`/`flow_`/`flow_cat_`）、空审批人占位符（`-`）、审批人类型统一引用 `FlowableConstants`，禁止散落字面量
4. **共享方法**：`FlowableApplyService.selectByProcInsId`/`updateStatusByProcInsId`/`selectByProcInsId(s)WithProcess`、`FlowableNodeConfigService.selectByProcessCodeAndVersion`/`groupByProcessCode`（运行态回填走最新已发布版本）、`FlowableProcessService.selectByProcessCode`、`FlowableProcessVersionService.selectDraft`/`selectLatestPublished`/`nextDraftVersion` 供 Rest 层复用，避免 Rest 层内联拼查询
5. **部署配置**：业务应用侧 `sh.flowable.server-url` 指向集群内 Service DNS；flowable-server 侧 `iam.session.white-list=/**`（一期集群内不鉴权）；勿为 sh-flowable-server 创建 Ingress

## 常见问题

| 问题 | 原因/解决 |
|------|-----------|
| server-url 回退 localhost | 未配置 sh.flowable.server-url，启动日志有 WARN，配置集群内 Service DNS |
| 定义查询分类过滤不一致 | 分类经 targetNamespace 归一化，仅改分类后需重新部署才生效 |
| 节点配置丢失人工设置 | XML 变更才重新解析并按 nodeKey 差量同步，未变更不会覆盖人工配置 |
| 发起报"暂不支持按角色/部门/直属上级/连续多级主管/脚本解析审批人" | 节点配置了动态审批人类型但业务系统未实现 FlowableOrgSpi，实现 SPI 并注册为 Spring Bean 即可 |
| 发起报"暂不支持转管理员策略" | 节点空审批人策略为 TO_ADMIN 但业务系统未实现 FlowableOrgSpi（getAdminUsers） |
| 发起报"审批人为空，已按挂起策略中断" | 节点配置了 SUSPEND 策略且审批人解析为空，配置审批人或改策略 |
| 动态审批人未生效（审批人为空跳过） | SPI 返回空集合或角色/部门/脚本编码配置为空，检查 FlowableOrgSpi 实现与 assigneeValue |
| 草稿提交报"仅草稿可提交"/"无权操作他人申请单" | submit 仅限 DRAFT 状态且本人申请单 |

---
更新时间：2026-12-19
