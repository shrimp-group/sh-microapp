---
name: micro-apps
description: 微应用模块知识总索引——涉及微应用编码、模块选择、依赖管理时调用。自动触发做轻量提示，手动调用展开完整索引。
---

# micro-apps 微应用知识总索引

## 核心规则

1. 当用户涉及 micro-* 微应用模块编码时，自动加载此 skill，根据用户意图匹配子技能
2. 当用户显式调用 `micro-apps` 时，展开完整索引并引导选择
3. 此 SKILL.md 只做路由——具体知识在子目录 `micro-*/SKILL.md` 中
4. 匹配到子技能后，调用对应子 skill（如 `Skill: micro-dict`）获取详细知识

## 可用子技能

### 数据管理类

| 子技能 | 路径 | 适用场景 |
|-------|------|---------|
| micro-dict | `micro-dict/SKILL.md` | 数据字典管理服务。字典类型 CRUD、字典项批量保存、跨环境 Copy/Paste 迁移、多字典查询、缓存刷新、DictCache Redis Pub/Sub 缓存、dictType 命名规范、级联更新、diff 增量写入 |
| micro-seq | `micro-seq/SKILL.md` | 序列号生成模块。按 prefix 生成唯一业务序列号，支持批量生成、自动补零、SERIALIZABLE 隔离防重复 |
| micro-material | `micro-material/SKILL.md` | 物料/素材管理模块。素材 CRUD、分组树管理、版本替换、引用绑定/解绑、所有权转移、选择器查询 |
| micro-form | `micro-form/SKILL.md` | 动态表单引擎模块。表单定义/版本状态机（DRAFT/PUBLISHED/ARCHIVED，CAS 发布）/字段集整版保存、数据实例 JSON 宽表全托管（提交 fail-fast 校验）、客户端渲染与提交、FormCache 缓存热更新；接口参数校验域已拆分至 micro-validate |

### 文件与文档类

| 子技能 | 路径 | 适用场景 |
|-------|------|---------|
| micro-fileos | `micro-fileos/SKILL.md` | 统一文件对象存储服务。支持阿里云 OSS、AWS S3、S3 兼容协议。文件上传/下载、签名链接、分片上传、Hash 去重、目录管理、Bucket 管理、图片处理参数、添加新 OSS 提供商 |
| micro-pdf | `micro-pdf/SKILL.md` | PDF 模板管理与渲染服务。基于 Thymeleaf + Flying Saucer。PDF 模板 CRUD、模板渲染生成 PDF、Mock 预览、缓存管理 |

### 消息与通知类

| 子技能 | 路径 | 适用场景 |
|-------|------|---------|
| micro-msg | `micro-msg/SKILL.md` | 消息通知模块。消息发送/接收、消息模板管理、用户消息记录与已读标记、用户消息配置 |
| micro-mask | `micro-mask/SKILL.md` | 数据脱敏模块。管理脱敏规则（正则/JS 脚本/兜底），通过 ResponseBodyAdvice 自动对响应 JSON 按 JSONPath 脱敏 |

### 审计与校验类

| 子技能 | 路径 | 适用场景 |
|-------|------|---------|
| micro-audit | `micro-audit/SKILL.md` | 数据变更审计模块。记录实体增删改的变更日志，支持字段级差异对比 |
| micro-rmcheck | `micro-rmcheck/SKILL.md` | 删除合规校验模块。管理删除检查规则与检查项，删除前自动校验数据是否被其他表引用 |
| micro-validate | `micro-validate/SKILL.md` | 接口参数校验模块。校验规则/校验项/验证器模板管理、ValidateAop 按 method+uri 拦截宿主接口参数（JSONPath 取值、仅校验第一个参数）、25 种内置验证器、ValidateRuleCache Redis 时间戳热更新缓存（自 micro-form 规则域迁出） |

### 支付类

| 子技能 | 路径 | 适用场景 |
|-------|------|---------|
| micro-pay | `micro-pay/SKILL.md` | 支付集成模块。支持微信支付 V3/支付宝/模拟支付的下单、回调、退款、超时取消。含积分支付集成 |

### 积分类

| 子技能 | 路径 | 适用场景 |
|-------|------|---------|
| micro-points | `micro-points/SKILL.md` | 积分账户模块。积分钱包、发放、试算、消费（冻结→异步扣减两阶段）、回退、过期、对账 |

### 微信类

| 子技能 | 路径 | 适用场景 |
|-------|------|---------|
| micro-wxmp | `micro-wxmp/SKILL.md` | 微信公众号模块。公众号配置、OAuth2 登录、消息路由/回复、菜单/素材管理、用户关注/取关、JSAPI 签名 |

### 基础设施类

| 子技能 | 路径 | 适用场景 |
|-------|------|---------|
| micro-liteflow | `micro-liteflow/SKILL.md` | LiteFlow 规则引擎模块。规则链（Chain）和脚本（Script）CRUD、配置 SQL 数据源、编写 NodeComponent 节点 |
| micro-fun | `micro-fun/SKILL.md` | 函数管理模块。函数分类树形管理、多语言脚本引擎（JavaScript/Python/Groovy/QLExpress/Ruby）动态执行，函数定义 CRUD、脚本在线测试与运行时调用 |
| micro-k8s | `micro-k8s/SKILL.md` | K8s 集群管理模块。多集群 kubeConfig 配置、通过 Kind 策略模式查询/创建/更新/删除 K8s 资源 |
| micro-autotest | `micro-autotest/SKILL.md` | REST API 自动化测试引擎。运行时扫描 REST 接口、自动 Mock 外部依赖、生成 MD+HTML 测试报告 |
| micro-dbview | `micro-dbview/SKILL.md` | 数据库管理工具。数据源管理、元数据查询、SQL 执行、DDL 操作、数据库权限控制 |
| micro-report | `micro-report/SKILL.md` | 低代码 SQL 报表模块。报表定义/历史版本/参数/结果字段管理、SQL 测试、`#{param}` 与 SELECT 列自动提取、动态查询执行、分页、EasyExcel 导出、ReportCache Redis Pub/Sub 缓存 |
| micro-flowable | `micro-flowable/SKILL.md` | 流程引擎对接模块。对接 sh-flowable-server（sh-flowable-client SDK）：流程设计/部署/节点配置/分类、申请与草稿提交、待办已办与审批动作、实例历史透传查询、审批意见、AOP client 异常监控落库 |
| micro-dag | `micro-dag/SKILL.md` | 嵌入式轻量分布式 DAG 业务编排引擎。流程定义/发布、实例发起、分布式对等调度（CAS 领取+租约故障转移）、失败自动重试、人工干预治理（中断/跳过/重置/重跑）、系统节点 handler 化（开始/结束/分支/定时器）、开始节点 cron 时间驱动、NodeHandler SPI 接入、过程日志 NODE_LOG |
| micro-shorturl | `micro-shorturl/SKILL.md` | 短网址模块。短链生成（同目标复用/自定义短码/冲突升位 6~8 位）、公开跳转 /d/*（正负缓存/惰性过期/404 单一文案防猜测）、PV/UV 访问统计（按短码/按业务分类）、管理端 |
| micro-ds | `micro-ds/SKILL.md` | 动态数据源模块（两级：client 运行时 + manager 维护）。`DsApi.use` 按编码路由、懒建池/引用计数/空闲回收、只读强制、无效编码不回退主库；数据源维护 REST（分页/详情/选项/新增/修改/删除/测试连接） |
| micro-config | `micro-config/SKILL.md` | 配置中心模块（两级：client 运行时 + manager 维护）。`ConfigApi` 编程式取值、启动期快照注册最高优先级 PropertySource（`@Value` 启动即读 DB）、`@Value` 动态刷新（模拟 Apollo：变更信号事件 + client 自查 DB 重拉 + 轮询兜底）、配置项校验链（非空/正则/SpEL）与变更历史维护 |

## 模块依赖关系

```
micro-dict      ← micro-form, micro-mask, micro-seq
micro-fileos    ← micro-pdf
micro-points    ← micro-pay
micro-ds-client ← micro-ds-manager (维护端依赖运行时，变更后 refresh 活跃池)
micro-config-client ← micro-config-manager (维护端依赖运行时，变更后 afterCommit 仅发布信号事件，client 自查 DB 重拉快照并刷新 @Value)
```

> micro-points/micro-pay 等存量模块不受影响，micro-dbview 完整迁移至 micro-ds 另行立项。

## 触发行为

### 自动触发（轻量模式）

当用户消息涉及微应用模块编码时：

1. 扫描用户意图，匹配子技能适用场景
2. 匹配到 1-2 个 → 直接调用对应子 skill
3. 匹配模糊 → 简短提示调用 `micro-apps` 查看完整索引

### 手动调用（完整模式）

用户显式 `Use Skill: micro-apps` 时，展示完整索引表和依赖关系，引导选择子技能。
