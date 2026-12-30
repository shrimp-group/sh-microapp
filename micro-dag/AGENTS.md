# micro-dag 分布式业务编排引擎

## 概述

嵌入式轻量分布式 DAG 编排引擎：流程定义/发布、实例发起、分布式对等调度（CAS 领取 + 租约故障转移）、
失败自动重试（FIXED/EXPONENTIAL 退避）、人工干预治理（中断/改参/跳过/重置/重跑/从节点重跑/终止）、
重跑清理钩子、唯一跟踪编码回填、自研分支表达式引擎、节点分类（保留值 SYSTEM/DEMO，业务自定义分类名）、
系统节点 handler 化（开始/结束/分支/定时器）、开始节点时间驱动（cron 定时自动发起实例）。

## 业务方接入

1. 引入依赖：

```xml
<dependency>
    <groupId>com.wkclz.microapp</groupId>
    <artifactId>micro-dag</artifactId>
</dependency>
```

2. 实现 NodeHandler 并注册为 Spring Bean（demo handler 标 DEMO，系统 handler 标 SYSTEM，
   业务节点返回自定义分类名；分类语义：保留值 SYSTEM/DEMO，空串归【默认分类】，仅用于设计器展示与筛选，不参与运行逻辑）：

```java
@Component
public class DataFetchHandler implements NodeHandler {
    public String nodeCode() { return "fetch"; }
    public String category() { return "数据接入"; }
    public NodeResult execute(NodeContext ctx) throws Exception {
        ctx.checkInterrupted(); // 长任务周期性检查协作式中断
        // 前置未满足：return NodeResult.notReady(Map.of("msg", "上游数据未落库"));
        return NodeResult.ok(Map.of("rows", 100)).withTraceCode("TRC-xxx");
    }
    public void cleanup(NodeContext ctx) { /* 重跑前清理历史数据 */ }
}
```

3. 执行建表脚本 `sql/dag_init.sql`，然后调用 `POST /micro-dag/process/create`（后端生成 dagCode，返回主表 id + 首发草稿版本 id，发布按版本 id 定位）+ `/process/version/publish`
   创建流程，`POST /micro-dag/process/version/update` 编辑 DRAFT 草稿，`POST /micro-dag/instance/launch` 发起实例（提交后自动广播调度唤醒，首节点即时领取）。
4. 可选：执行 `sql/dag_demo.sql` 灌入 14 条全场景演示流程（幂等，dag_code 前缀 dag_demo_，配合 `dag.demo-enabled=true` 使用）

## 配置项（dag.*）

| 配置 | 默认值 | 说明 |
|---|---|---|
| dag.enabled | true | 引擎开关（调度器/Worker/监听器），false 时仅 REST 可用 |
| dag.scheduler.interval-ms | 5000 | 轮询兜底间隔 |
| dag.scheduler.batch-size | 20 | 单轮单实例最多领取任务数 |
| dag.worker.threads | CPU*2 | 执行线程池大小 |
| dag.lease.fixed-ms | 120000 | 租约兜底时长 |
| dag.channel | auto | auto=事件唤醒+轮询兜底 / db=仅轮询 / pubsub=仅事件 |
| dag.demo-enabled | false | demo handler 注册开关（见下） |
| dag.trigger.enabled | true | START 节点时间驱动触发器开关 |
| dag.trigger.fallback-interval-ms | 300000 | 事件丢失时的低频兜底校对间隔，<=0 禁用（纯事件驱动） |
| dag.log.max-chars | 8000 | 单节点过程日志缓冲上限（字符数），超出丢弃并标记截断 |
| dag.log.flush-interval-ms | 3000 | 过程日志定时落库间隔 |
| dag.def-cache-ttl-ms | 30000 | 定义加载缓存 TTL（load 结果按 dagCode:version 进程内缓存），<=0 关闭缓存 |

## 系统 Handler（内置，永久生效）

`handler/system` 包内置 4 个系统 handler，无条件注册（不受 dag.demo-enabled 影响），category=SYSTEM。
START/END/BRANCH 节点统一走 worker 执行链路；存量定义（特殊节点无 handler）由调度器直达成功兼容。

| nodeCode | 名称 | 说明 | 入参 | 输出 |
|---|---|---|---|---|
| system-start | 系统-开始节点 | 透传入参供下游 `${out.<node>.*}` 引用；支持时间驱动；参数定义 triggerType/cron/triggerParams | 节点 params | 入参透传 |
| system-end | 系统-结束节点 | 直接成功 | 任意 | `{}` |
| system-branch | 系统-分支节点 | 出边条件求值明细（launch 时 branches 快照进 inputParams；下游就绪判断逻辑不变） | branches（toCode→whenExpr，launch 自动写入） | `{branches: {toCode: bool}, selected: [toCode]}` |
| system-timer | 系统-定时器 | 等待到点后成功（分片 sleep + 协作式中断），全局定时器节点无需业务实现；触发前校验直接上游完成状态（SUCCESS/SKIPPED 视为完成，存在未完成置失败等人工干预，launch 时 upstreams 快照进 inputParams）；参数定义 时/分/秒延时与 cron，总延时上限 24h，target 取两者较晚者 | delayHours（0~24）/ delayMinutes（0~59）/ delaySeconds（0~59）/ cron（Spring 6 域，等待到下一个触发点）/ upstreams（launch 自动写入，实例参数不可覆盖） | `{waitedMs, targetTime}` |

### 开始节点时间驱动

START 节点 params 配置触发方式（缺省 MANUAL 手动 launch）：

```json
{"triggerType": "TIMER", "cron": "0 0 2 * * *", "triggerParams": {"bizKey": "value"}}
```

- `DagTriggerScheduler` 事件驱动精确调度：启动全量加载 PUBLISHED 定义（内存触发状态 dagCode → cron/nextFire/triggerParams），单线程 executor（daemon）按槽位 nextFire 调度 one-shot 任务到点自动 launch 实例（毫秒级误差）
- 发布刷新：publish 成功广播 TRIGGER_REFRESH（DagRedisPublisher → DagTriggerRefreshListener），refresh(dagCode) 取消旧调度并重建该流程触发状态（空 dagCode 全量重建）；fallback 低频校对兜底事件丢失（版本差异逐个 refresh + 调度任务缺失/已结束且 nextFire 已到时重排）
- 幂等：traceCode = `TIMER-{dagCode}-v{version}-{槽位时间}`，同一触发点仅发起一个实例；Redis 锁防集群竞争
- 语义：触发后以原槽位时间推进 nextFire=cron.next(槽位时间)（launch 成功/幂等跳过/锁竞争跳过/失败均推进）；停机期间错过的历史槽位不补触发，从当前时间重新起算；触发状态内存态，重启自动重建
- `dag.enabled=false` 或 `dag.trigger.enabled=false` 时触发器不运行（init 不注册调度，refresh 与兜底均跳过），手动 launch 不受影响
- 校验：triggerType=TIMER 时 cron 必填且可解析（DagValidator）

## Demo Handler（可选）

`handler/demo` 包内置 6 个演示 handler（category=DEMO），`dag.demo-enabled=true` 时注册到设计器 handler 列表，默认关闭不注册（业务接入时不注册 demo 节点）。
GraalJS 依赖为 optional，classpath 缺失时 `demo-script-exec` 自动跳过注册（版本须与运行 JDK 匹配，23.x 不兼容 JDK 25）。

| nodeCode | 名称 | 入参 | 输出 |
|---|---|---|---|
| demo-log-print | 演示-日志打印 | 任意 | `{echo: 入参}` |
| demo-delay | 演示-延时 | ms（默认 1000，上限 300000） | `{sleptMs}`；演示协作式中断 |
| demo-transform | 演示-数据转换 | 任意 | 入参合并 + `processedAt` |
| demo-http-call | 演示-HTTP调用 | url（必填）、method、headers、body | `{status, body}`（body 截断 2000 字符） |
| demo-script-exec | 演示-JS脚本 | script（定义 `handle(input)`）、input（缺省为全部入参） | handle 返回对象原样输出，标量包装为 `{result}` |
| demo-fail | 演示-可控失败 | failTimes（前 N 次失败，缺省 0）、msg | 前 N 次 `{attempt, msg}` 失败，之后 `{attempt, msg: success}` 成功并回填 trace_code；演示显式失败、RETRYING、过程日志(NODE_LOG)、trace 回填 |

全部 demo handler 均上报过程日志（ctx.log → NODE_LOG），实例监控执行记录时间线可查看正常执行的过程日志（demo-fail 之外此前无上报）。

## 核心机制速记

- 状态推进双通道：完成事件即时回调 + 轮询兜底，汇合于 DB CAS，天然幂等
- 节点参数 schema：NodeHandler.paramSchema() 声明参数定义（NodeParamDef：key/label/type/必填/requiredWhen/范围/选项），随 handler/list 下发，设计器按定义渲染参数表单（表单/JSON 双模式）；DagValidator 保存与发布时按定义校验（必填/范围/CRON/DATETIME/SELECT/KEY_VALUE），schema 未声明的自由键不拦截；免 handler 的 START 节点 cron 校验按 nodeType 兜底
- 入口/汇点约束：定义必须恰有 1 个 START 与 1 个 END，START 为唯一入口（全图仅其入度为 0）、END 为唯一汇点（全图仅其出度为 0），保存与发布共用校验（publish 内旧的"缺少起始节点"临时检查已删除）
- 版本行乐观锁占位：updateDraft 入口与 publish 状态翻转均走乐观锁更新（BaseMapper updateById 自动 version+1），影响 0 行时显式拒绝（"草稿/版本正在被其他操作处理"），防止并发保存/发布的双事务"先删后插"撞 dag_node/dag_edge 唯一键（uk_def_node）；createDraft 的并发由 uk_code_version 唯一索引兜底（DuplicateKeyException 转业务提示）
- 节点/边批量重建：保存/发布重建 dag_node/dag_edge 行采用 insertBatch/deleteByIds 批量 SQL（服务层空列表显式跳过），SQL 条数与节点/边数量无关，保存耗时与节点数解耦
- 执行日志批量化：级联跳过（advance）/干预重跑（rerunFrom/跳过补救）/租约回收/过程日志 flusher 的多条执行记录收集后单次 logBatch→insertBatch 落库（空列表跳过，flusher 逐 ctx drain 后合并落库）
- 节点状态批量更新：级联跳过（cascadeSkipNodes）/干预重跑（resetForRerun）/跳过补救（resetForRescue）/终止中断（interruptRunningNodes）为单条批量 UPDATE（instance_code + node_code IN 定位，version 自增），循环内无单条 DB 操作（终止广播循环内仅 Redis 发布）；单节点干预（interrupt/params/reset/rerun）仍走乐观锁 updateById
- 边类型枚举：EdgeType（NORMAL/CONDITION），定义保存时 type 为空默认 NORMAL
- 流程分页聚合：流程分页的版本状态聚合为单次 listByDagCodes IN 批量查询 + 内存按 dagCode 分组（原逐行 selectByEntity N+1 已消除），EDITING/PUBLISHED 聚合语义不变
- 定义加载缓存：load(dagCode, dagVersion) 结果按 dagCode:version 进程内缓存（TTL dag.def-cache-ttl-ms 兜底，<=0 关闭），本机 createDraft/updateDraft/publish 重建节点/边行后失效该 dagCode 全部条目，其他节点经 TRIGGER_REFRESH 广播同步失效（空 dagCode 清空全部）；DagDefModel 为不可变快照（主表改名后 dagName 在 TTL 内可能旧值，由 TTL 兜底）
- 就绪领取唯一入口：DagScheduler.scan() 的 casClaim，防重复执行
- 故障转移：租约过期（lease_expire_time < now）→ attempt ≤ maxRetry 重置 PENDING 重派，attempt 耗尽置 FAILED（error_msg=租约过期回收，重试次数已耗尽）
- 重试：失败且 attempt ≤ maxRetry → RETRYING + next_retry_time，到期由调度提升
- 分支：上游完成后对出边求值（`${ctx.*}` / `${out.<node>.*}` + 比较 + and/or），不满足级联 SKIPPED；级联跳过仅在全部入边确定性不满足（SUCCESS 上游条件求值 false、链式 SKIPPED）时触发；上游 FAILED/MANUAL_STOPPED/PENDING/RUNNING/RETRYING 属未定状态，下游保持 PENDING 等待不跳过
- 定时器触发语义：system-timer 执行入口校验直接上游完成状态（SUCCESS/SKIPPED 视为完成，存在未完成置失败等人工干预，上游编码由 launch 快照进 inputParams 的 upstreams 键，实例参数不可覆盖）；延时为 时/分/秒 三参数相加（上限 24h 封顶），target 取延时与 cron 两者较晚者（cron 为 Spring 6 域，等待到下一个触发点）
- 发起即调度：launch 事务提交后广播调度唤醒（afterCommit → publisher.wakeUp，发布失败降级 warn 由轮询兜底），首节点秒级领取，不必等轮询周期
- 失败等待：节点 FAILED/MANUAL_STOPPED 后下游保持 PENDING 等待，实例在无在途节点（RUNNING/RETRYING）时置 FAILED；人工 rerun / rerun-from 恢复后下游继续推进
- 跳过补救：skip 非运行态节点 → 下游闭包内凭级联原因（上游分支条件不满足）识别被连锁 SKIPPED 的节点重置 PENDING 重新调度（跳过视为上游满足，下游继续执行），FAILED 实例回 RUNNING；人工跳过的下游节点不受影响。注意 SKIPPED 上游 satisfiesDownstream=true，实例 RUNNING 时手动 skip PENDING 节点本就不级联
- 特殊节点直达：仅 START/END/BRANCH 且 handler 为空（存量兼容）领取后直达成功；有 handler 一律走 worker
- 节点分类：保留值 SYSTEM 永久生效 / DEMO 受 dag.demo-enabled 限制；业务节点自定义分类名（支持中文），空串归【默认分类】，仅用于设计器展示与筛选，不参与运行逻辑
- 清理钩子：重跑目标 attempt > 0 → cleanup_flag=1 → 执行前先调 handler.cleanup
- 显式失败：handler 返回 NodeResult.fail(output) → 派发 FAIL（output 含 String 类型 msg 键时作为失败消息；output 写入 output_json，RETRYING/FAILED 均写）
- 未就绪：handler 返回 NodeResult.notReady(output) → 派发 NOT_READY 事件并复用失败重试链路（RETRYING + FIXED/EXPONENTIAL 退避），attempt 耗尽转 FAILED；output 含 String msg 键时作为未就绪原因写入 error_msg
- 过程日志：handler 调 ctx.log(message) 内存缓冲（线程安全，上限 dag.log.max-chars，超限丢弃并置 truncated）；
  flusher 单线程按 dag.log.flush-interval-ms 扫描落库 NODE_LOG 事件（log_text 独立字段，无 detail_json），节点终态 finally 兜底 flush 一次并补 `...[truncated]` 标记；
  落库异常在 flush 内部消化（log.error 显形），防止 scheduleAtFixedRate 任务被异常永久取消导致 flusher 静默停摆
- 执行耗时：实例详情按节点计算 lastCostMs（最后一次 CLAIM → 该次终态事件 SUCCESS/FAIL/NOT_READY/TIMEOUT/INTERRUPT/LEASE_RECLAIM 的时间差；RUNNING 未结按当前时刻持续计算），画布节点/气泡展示用
- DDL 迁移（存量库升级时执行，新建库直接用最新表定义）：`ALTER TABLE dag_execution_log MODIFY detail_json JSON;` `ALTER TABLE dag_execution_log ADD COLUMN log_text TEXT COMMENT '过程日志内容(NODE_LOG 专用)';`（迁移前校验存量 detail_json 均为合法 JSON）；节点超时可空迁移：`ALTER TABLE dag_node MODIFY COLUMN timeout_ms BIGINT NULL COMMENT '节点超时 ms，NULL/0=不限时';` `ALTER TABLE dag_node_instance MODIFY COLUMN timeout_ms BIGINT NULL COMMENT '节点超时 ms，NULL/0=不限时(定义快照)';`（timeoutMs 留空/0 均为不限时，DagWorkerExecutor 与 DagLeaseHelper 按 null/<=0 同义处理）

## API 一览（前缀 /micro-dag，详见 rest/Route.java）

流程 page/create · 版本 create/update/publish/detail/list · handler/list · expression/preview ·
实例 launch/page/detail/terminate/rerun-from（body 可选 instanceParamsJson，非空时同步 bizParamsJson 与 contextJson；page 支持 instanceCode/traceCode/status/dagCode 等值 + createTimeBegin/createTimeEnd 创建时间范围过滤，含头含尾：begin ≥、end ≤） · 节点 detail/interrupt/params/skip/reset/rerun（body 可选 inputParamsJson，非空时重设节点参数） ·
stats/dashboard（概览统计：流程数/历史执行总数/今日发起/今日成功/今日失败/运行中 + 近 7 天趋势（无数据日补 0）+ 最近 10 条实例，4 条常数条 SQL 无循环 DB）

## 前端（独立工程 sh-dag-ui，appCode=dag）

- Dashboard：业务编排概览首页（stats/dashboard 数据驱动）——统计卡片行（流程数/历史执行/今日发起/今日成功/今日失败/运行中，卡片可点击带过滤跳转实例列表）、近 7 天趋势轻量条形图、最近 10 条执行实例表（行点击进实例详情）
- DagProcessList：流程分页列表（一条流程一条记录，聚合状态 EDITING/PUBLISHED 与最新版本列，
  操作仅设计+历史版本），设计动作经全屏弹窗内嵌设计器；无草稿时以最新已发布版本为底稿打开，
  发布按钮收归设计器 footer（关闭弹窗刷新列表）；footer 保存/发布/关闭按钮带 loading 与互斥禁用防双击（保存与发布进行中关闭按钮禁用），后端另有乐观锁占位兜底
- VersionHistoryDialog：版本历史弹窗（版本列表 + 全屏只读画布查看，草稿按 status 显示"草稿 vN"（N 为未来发布版本号），发布版本显示 vN）

> 版本号语义：首发草稿即 v1，后续草稿 = 最后已发布版本 + 1，发布仅翻转状态并重挂节点/边行（兼容存量 v0 草稿发布时自动升为正确版本号），全程无 0 版本。
- DagDesigner：纯设计器（左信息栏[编码/必填名称] / 左 handler 面板 / 中画布[自动布局悬浮] / 右属性面板），保存/发布/关闭为全局按钮固定右下角
- DagInstanceList：实例分页列表（查询[含创建时间范围]/发起/详情/终止），状态中文展示，不做定时刷新（关闭详情弹窗后刷新），详情动作经全屏弹窗内嵌详情组件；支持 route.query 预填 status/时间范围（dashboard 卡片跳转带过滤）
- DagGraph：X6 画布封装——节点左右端口磁吸连线（仅 out→in）、mousedown 即选中、
  拖动坐标实时回写 def、拖入与连线均为增量操作（不做全量 render，避免坐标回跳重排）、
  readonly 模式节点本体保持类型配色，执行状态经右上角标圆点（状态色）+ 第二行中文状态文字呈现，
  第三行独立展示最后一次执行耗时（costMap，XhXmXsXms 格式，"耗时：XhXmXsXms"）
- DagInstanceDetail：实例详情（全屏 dialog 内嵌组件，支持 instanceCode prop + route query 兜底）——实例/节点状态中文、
  节点七态色板着色 + 画布状态图例、点击节点经 el-popover 气泡展示概要（含耗时行）与干预操作（中断/跳过/重置/重跑），
  执行记录时间线由气泡入口打开 NodeDetailDrawer 弹窗查看（事件枚举中文）
- NodeDetailDrawer：执行记录时间线弹窗（仅承载 logs，事件枚举中文展示，由气泡入口打开）
