# micro-config 模块开发指南

## 模块概述

micro-config 是 sh-microapp 微应用集合中的配置中心模块，模拟 Apollo 核心能力：配置项统一维护（校验链 + 变更历史）、启动期配置快照注入 Environment、`ConfigApi` 编程式取值、`@Value` 动态刷新（变更无需重启）。刷新机制：manager 变更后发布进程内信号事件，client 自行查库全量重拉快照并刷新 `@Value`，另加低频轮询兜底（事件丢失可追平）；DB 为唯一事实源。

- **GroupId**: `com.wkclz.microapp`
- **父工程**: `micro-config`（聚合，无代码）
- **二级模块与依赖方向**: `micro-config-manager → micro-config-client`（client 不依赖 manager）
  - `micro-config-client`：包 `com.wkclz.micro.config.client`，运行时能力——配置快照加载、`ConfigApi` 取值、`@Value` 动态刷新；使用方唯一依赖
  - `micro-config-manager`：包 `com.wkclz.micro.config.manager`，API 前缀 `/micro-config`，配置项维护端，变更后 afterCommit 仅发布进程内信号事件
- **数据表**: `config_item`（配置项主表）、`config_history`（变更历史表）
- **设计文档**: `.trae/specs/add-config-center/spec.md`

## 架构设计

```
sh-mdm-ui 管理页（配置项管理 / 变更历史）
    ↓ REST /micro-config/item/*、/micro-config/history/*
micro-config-manager（维护端）
    ConfigItemRest / ConfigHistoryRest
        → ConfigItemService（校验链 → 落库 → 变更历史（同事务）→ afterCommit）
        → ConfigVerifyHelper（非空 → 正则 → SpEL 函数）
        │ afterCommit：publishEvent(ConfigRefreshEvent)（仅信号，无 payload）
        ↓ 依赖
micro-config-client（使用方唯一依赖）
    ConfigSnapshotHolder（内存快照容器，adopt 启动期 PropertySource 活跃值视图）
    ConfigSnapshotLoader（共用原生 JDBC 全量加载器，EPP 启动期与运行时刷新共用）
    ConfigSnapshotReloader（信号/轮询触发 → 查库全量重拉 → diff 变更 keys → holder.loadAll）
    ConfigPollingRefresher（低频轮询兜底，daemon 单线程，间隔 micro-config.refresh-interval）
    ConfigRefreshListener（@EventListener 收到信号 → reloader.reload → 按 diff keys 刷新 @Value）
```

client 启动链路：

```
宿主启动
  → spring.factories 注册的 ConfigEnvironmentPostProcessor（早于容器装配）
      经共用加载器 ConfigSnapshotLoader 读 spring.datasource.* 原生 JDBC 全量拉取 config_item（deleted=0）
      → ConfigPropertySource（microConfigPropertySource）addFirst 最高优先级
      → ConfigSnapshotHolder.offerStartup 静态暂存
  → 容器装配：ConfigSnapshotHolder.afterPropertiesSet adopt 属性源活跃值视图 + 填充快照
  → @Value("${key:default}") 解析时直读 DB 配置（优先级高于 application.yml）
```

| 机制 | 说明 |
|------|------|
| 快照优先级 | `microConfigPropertySource` addFirst 于 Environment，启动期 `@Value` 直接读到 DB 配置 |
| 同源 adopt | PropertySource 的 source 即 holder 活跃值视图（同一 Map），快照更新与 Environment 解析同源，PropertySource 实例不变、内容原地生效 |
| 启动容错 | `spring.datasource.url` 缺失或 JDBC 异常均 `log.warn` 跳过，配置中心缺失不阻断宿主启动 |
| 高频取值 | `ConfigApi` 直读内存快照 Map，无每次 DB 查询 |
| 运行时刷新 | 信号事件（afterCommit）+ 轮询兜底 → `ConfigSnapshotReloader` 查库全量重拉并 diff 变更 keys → `holder.loadAll` → 按 diff keys 刷新 `@Value` |
| 类型解析 | 值类型依据 `ConfigType`（STRING/INT/LONG/DOUBLE/BOOLEAN/JSON/TEXT），数值/布尔解析失败抛 `ValidationException` |

## 目录结构

```
micro-config/
├── pom.xml                                  # 聚合
├── AGENTS.md
├── docs/ddl.sql                             # config_item / config_history 建表
├── micro-config-client/
│   └── src/main/java/com/wkclz/micro/config/client/
│       ├── ConfigClientAutoConfig.java      # @AutoConfiguration + @ComponentScan（无 Mapper）
│       ├── api/ConfigApi.java               # 编程式取值（get/getString/getInt/getLong/getDouble/getBoolean/getList）
│       ├── config/
│       │   ├── ConfigEnvironmentPostProcessor.java  # spring.factories 注册；经共用加载器启动期 JDBC 快照 + addFirst
│       │   ├── ConfigSnapshotLoader.java    # 共用原生 JDBC 全量加载器（读 spring.datasource.*，启动期与运行时刷新共用）
│       │   └── ConfigPropertySource.java    # microConfigPropertySource（活跃值视图）
│       ├── service/
│       │   ├── ConfigSnapshotHolder.java    # 内存快照容器（adopt/loadAll/get/valueView/isAdopted）
│       │   └── ConfigSnapshotReloader.java  # 查库全量重拉 → diff 变更 keys → loadAll（ReentrantLock 防并发）
│       ├── refresh/
│       │   ├── ConfigValueProcessor.java    # BeanPostProcessor 扫描记录 @Value 注入点
│       │   ├── ConfigRefreshListener.java   # 事件监听 → reload → 按 diff keys 反射赋值（公开 refresh(keys)）
│       │   ├── ConfigPollingRefresher.java  # 轮询兜底：daemon 单线程定时 reload，间隔 micro-config.refresh-interval
│       │   └── SpringValue.java             # 注入点记录（bean/member/expression/keys）
│       ├── event/ConfigRefreshEvent.java    # 无 payload 进程内信号事件
│       └── bean/
│           ├── constant/ConfigConstants.java # PropertySource 名/快照 SQL/数据源键/占位符正则/轮询间隔配置键
│           ├── enums/ConfigType.java         # 类型枚举（client/manager 共用）
│           └── dto/ConfigSnapshot.java       # 快照条目（key/value/type）
└── micro-config-manager/
    └── src/main/java/com/wkclz/micro/config/manager/
        ├── ConfigManagerAutoConfig.java     # @Configuration + @ComponentScan + @MapperScan
        ├── bean/
        │   ├── entity/                      # ConfigItem / ConfigHistory
        │   ├── enums/ConfigAction.java      # CREATE/UPDATE/DELETE
        │   ├── req/                         # ItemPage/ItemCreate/ItemUpdate/ItemRemove/HistoryPage Req
        │   └── resp/                        # ItemPage/ItemCreate/HistoryPage Resp
        ├── mapper/                          # ConfigItemMapper / ConfigHistoryMapper
        ├── service/                         # ConfigItemService（维护 + afterCommit 发信号）/ ConfigHistoryService（历史分页）
        ├── helper/ConfigVerifyHelper.java   # 校验链（非空 → 正则 → SpEL）
        └── rest/                            # Route + ConfigItemRest / ConfigHistoryRest（6 端点）
```

resources：client 含 `META-INF/spring.factories`（EnvironmentPostProcessor 注册）与 `META-INF/spring/...AutoConfiguration.imports`；manager 含 `AutoConfiguration.imports` 与 `mapper/*.xml`。

## API 端点清单（manager 维护端）

前缀 `/micro-config`（`rest/Route` 常量），需鉴权：

| 方法 | 路径 | 请求 | 响应 | 说明 |
|------|------|------|------|------|
| GET | `/item/page` | `ConfigItemPageReq`（current/size + configKey 模糊） | `R<PageData<ConfigItemPageResp>>` | 按 sort,id 排序 |
| GET | `/item/info` | `IdReq(id)` | `R<ConfigItemPageResp>` | 不存在抛 `ValidationException` |
| POST | `/item/create` | `ConfigItemCreateReq`（configKey 必填/configValue/configType 默认 STRING/description/nullable 默认 1/verifyRegex/verifyFun/sort 默认 0/remark） | `R<ConfigItemCreateResp(id, configKey)>` | 键唯一（含已逻辑删除记录），经校验链，写 CREATE 历史 |
| POST | `/item/update` | `ConfigItemUpdateReq`（id+version + 同 create 字段，configKey 忽略） | `R<Void>` | value 等整表覆盖（null 即清空）、type/nullable/sort 留空保持；乐观锁，写 UPDATE 历史 |
| POST | `/item/remove` | `ConfigItemRemoveReq(id)` | `R<Void>` | 逻辑删除，写 DELETE 历史（old_value=删除前值） |
| GET | `/history/page` | `ConfigHistoryPageReq`（current/size + configKey 精确） | `R<PageData<ConfigHistoryPageResp>>` | create_time 倒序 |

响应字段：`ConfigItemPageResp` = id/configKey/configValue/configType/description/nullable/verifyRegex/verifyFun/sort/remark/version/updateTime；`ConfigHistoryPageResp` = id/configKey/oldValue/newValue/action/createBy/createTime。

变更成功后（新增/修改/删除）统一执行：`config_history` 同事务写入 → 事务提交后（`TransactionSynchronization.afterCommit`）仅发布进程内信号事件 `ConfigRefreshEvent`（无 payload）；client 收到信号自行查库全量重拉，diff 出变更 keys 后刷新快照与 `@Value`。

## @Value 动态刷新机制

1. **记录**：`ConfigValueProcessor`（BeanPostProcessor）在 Bean 初始化后扫描目标类（`AopUtils.getTargetClass` 取代理目标类）的字段与单参方法上的 `@Value`，正则 `\$\{([^}]+)}` 提取全部占位符 key（首个冒号前为 key、其后为默认值）；无占位符的表达式（纯常量/SpEL）不记录；记录为 `SpringValue{bean, member, expression, keys}`
2. **触发**：两条路径汇入 `ConfigSnapshotReloader.reload()`——① manager 变更落库 → afterCommit 仅发布无 payload 信号事件 `ConfigRefreshEvent`，`ConfigRefreshListener` 收到信号触发；② `ConfigPollingRefresher` 按 `micro-config.refresh-interval`（默认 30 秒，`<=0` 关闭）轮询兜底，事件丢失可追平
3. **重拉与 diff**：reloader 经共用加载器 `ConfigSnapshotLoader` 查库全量重拉 → 与内存快照 diff 出变更 keys（含删除 key）→ 有变更才 `holder.loadAll`（PropertySource 内容原地生效）；`ReentrantLock` 串行化事件与轮询的并发重拉，查库失败 `log.error` 保留旧快照，holder 未 adopt 时 `log.warn` 跳过
4. **刷新**：`ConfigRefreshListener.refresh(keys)`（公开方法，轮询复用）遍历已记录注入点，keys 与变更 keys 有交集才处理；`beanFactory.resolveEmbeddedValue(expression)` 重解析原始表达式 → `ConversionService` 类型转换 → 反射赋值（AOP 代理经 `AopProxyUtils.getSingletonTarget` 对单例 target 赋值）
5. **默认值回退**：配置项删除经 diff 计入变更 keys，`holder.loadAll` 移除后 `${key:default}` 解析不到时自动回退 default
6. **容错**：单条刷新失败 `log.error` 不中断其余条目；未被任何 `@Value` 引用的 key 变更仅更新快照（`ConfigApi` 可读到新值），无注入点可刷新、不报错

## 值校验链

`ConfigVerifyHelper.verify`（create/update 均执行，顺序固定）：

| 步骤 | 规则 | 拒绝提示 |
|------|------|----------|
| 非空 | `nullable=0` 且值为空 | 配置[key]不可为空 |
| 跳过 | 值为空且 nullable=1 | 跳过正则/函数校验 |
| 正则 | `verify_regex` 非空时 `value.matches(regex)` | 不满足正则校验 / 正则表达式非法（正则语法错误） |
| 函数 | `verify_fun` 非空时执行 SpEL | 验证函数非法（语法错误）/ 不满足函数校验（执行异常、结果非 Boolean、结果 false） |

SpEL 安全语义：`StandardEvaluationContext` 仅注入 `#value` 变量（原始字符串值），不设置 root 对象与 Bean 解析器，限制表达式攻击面；示例 `#value.length() >= 3 && #value.length() <= 10`，结果须为 `Boolean.TRUE`。

配置键格式：`^[A-Za-z][A-Za-z0-9._-]{1,127}$`（字母开头，仅含字母/数字/点号/下划线/中划线，长度 2~128，支持 `greeting.name` 点号分层）；唯一性检查含已逻辑删除记录，与唯一索引 `uk_config_key(config_key, deleted)` 语义一致。

## 接入示例

### 使用方（仅需取值与动态刷新能力）

```xml
<dependency>
    <groupId>com.wkclz.microapp</groupId>
    <artifactId>micro-config-client</artifactId>
</dependency>
```

1. 执行 [docs/ddl.sql](docs/ddl.sql) 在主库建表 `config_item`/`config_history`（配置项由维护端录入）
2. 主库连接配置 `spring.datasource.*` 不变，client 启动期复用该连接加载快照
3. 业务代码取值：

```java
@Resource
private ConfigApi configApi;

// 编程式取值（直读内存快照）
String raw = configApi.get("biz.flag");                // 不存在返回 null
String withDefault = configApi.get("biz.flag", "off"); // 不存在返回默认值
Integer limit = configApi.getInt("biz.limit");         // 解析失败抛 ValidationException
List<String> hosts = configApi.getList("biz.hosts");   // JSON 数组或逗号分隔

// @Value 注入：启动期直读 DB 配置，变更后自动刷新（无需重启）
@Value("${biz.flag:off}")
private String flag;
```

### 维护端（需要配置管理能力）

```xml
<dependency>
    <groupId>com.wkclz.microapp</groupId>
    <artifactId>micro-config-manager</artifactId>
</dependency>
```

1. manager 自动传递依赖 client，无需重复引入
2. 权限系统配置菜单，sh-mdm-ui 进入"配置中心"（`src/views/micro/config/configcenter/`）维护配置项；保存后 client 收到信号事件自行查库重拉快照，并刷新本实例的 `@Value` 注入点

## 数据库表

建表语句见 [docs/ddl.sql](docs/ddl.sql)。公共字段遵循项目模板（id/sort/create_*/update_*/remark/version/deleted），字符集 utf8mb4 / utf8mb4_unicode_ci；key/desc 为 MySQL 保留字，字段命名采用 `config_key`/`description`。

### config_item 配置项主表

| 字段 | 说明 |
|------|------|
| `config_key` | 配置键，唯一索引 `uk_config_key(config_key, deleted)` |
| `config_value` | 配置值（text） |
| `config_type` | 类型 STRING/INT/LONG/DOUBLE/BOOLEAN/JSON/TEXT，默认 STRING |
| `description` | 描述 |
| `nullable` | 是否可空 0-不可空 1-可空（默认） |
| `verify_regex` | 验证正则，空则不校验 |
| `verify_fun` | 验证函数（SpEL，`#value` 引用原值，返回 Boolean），空则不校验 |

### config_history 变更历史表

| 字段 | 说明 |
|------|------|
| `config_key` | 配置键，索引 `idx_key_time(config_key, create_time)` |
| `old_value` | 旧值（新增时为 NULL） |
| `new_value` | 新值（删除时为 NULL） |
| `action` | 动作 CREATE/UPDATE/DELETE |
| `create_by`/`create_time` | 操作人/操作时间（复用公共字段） |

## 配置项

| 配置键 | 说明 |
|--------|------|
| `micro-config.refresh-interval` | client 轮询兜底间隔（double，单位秒），默认 30；`<=0` 关闭轮询，不配置取默认 |

除轮询间隔外无其他新增配置项：client 启动期与运行时刷新均直接读取宿主 `spring.datasource.url/username/password/driver-class-name` 复用主库连接加载快照。

## 测试与覆盖率

- `micro-config-client` 50 个测试（11 个测试类）：`ConfigClientStartupTest`（端到端装配：EPP 快照加载 → `@Value` 直读 DB → 信号事件 → reloader 重拉 → 动态刷新）、`ConfigApiTest`(10)、`ConfigRefreshTest`(9)、`ConfigEnvironmentPostProcessorTest`(5)、`ConfigSnapshotHolderTest`(4)、`ConfigTypeTest`(3)、`ConfigPropertySourceTest`(1)、`ConfigRefreshEventTest`(1)、`ConfigSnapshotLoaderTest`(4)、`ConfigSnapshotReloaderTest`(4)、`ConfigPollingRefresherTest`(8)（后三个为本次新增）；testsupport 提供 `ConfigClientTestApplication`/`ConfigTestDb`（H2 内存库）/`ValueHolderBean`
- `micro-config-manager` 48 个测试（6 个测试类）：`ConfigItemServiceTest`(22)、`ConfigVerifyHelperTest`(11)、`ConfigItemRestTest`(9)、`BeanCopyCoverageTest`(4)、`ConfigHistoryRestTest`(1)、`ConfigHistoryServiceTest`(1)；纯 Mockito / standalone MockMvc 单测，不依赖 Spring 上下文
- **不能使用 `@SpringBootTest`**：sh-spring 的 `EncryptablePropertySource` 不是 `MapPropertySource`，Boot 4.2 的 `SpringBootTestRandomPortContextCustomizer` 对 Inlined Test Properties 强转会失败；client 端到端以 `SpringApplicationBuilder` 手动启动（同 micro-ds 约束）
- 质量门禁 `mvn verify`：checkstyle 0 违规 + 两模块 LINE 覆盖率 100%（`*AutoConfig`/`Route` 排除）

## 注意事项

1. **holder adopt 机制**：sh-spring 的 `SensitiveConfigEnvironmentPostProcessor` 会包装 PropertySource，故 client 不经 environment 反查属性源，而由 EPP 启动期静态暂存 + holder 装配时 adopt 活跃值视图，保证快照与 Environment 解析同源；运行时刷新（reloader `loadAll`）要求 holder 已 adopt，未 adopt（启动期加载失败）时 `log.warn` 跳过刷新，PropertySource 实例不变、内容原地生效
2. **信号事件仅作触发**：历史与配置同事务写入，`ConfigRefreshEvent` 发布经 `TransactionSynchronization.afterCommit` 延迟到事务提交后执行，client 收到信号自行查库重拉，拉取的必然是已提交数据；事务回滚不通知
3. **key 格式与唯一性**：`^[A-Za-z][A-Za-z0-9._-]{1,127}$`；唯一性含已逻辑删除记录（已删 key 不可复用），并发落库 `DuplicateKeyException` 转友好提示"配置项已存在"
4. **update 合并语义**：configValue/description/verifyRegex/verifyFun/remark 整表覆盖（传 null 表示清空），configType/nullable/sort 留空保持原值，configKey 忽略（以库中原值为准，key 创建后不可修改）；id+version 乐观锁，失败提示"配置已被修改，请刷新后重试"
5. **部署语义与多实例**：信号事件仍为进程内，仅通知本实例（事件触发的实时刷新限同进程实例）；但轮询兜底按 `micro-config.refresh-interval` 间隔查库，多实例部署时各实例均可经轮询自行追平，Redis Pub/Sub 广播为未来扩展点
6. **前端页面**：sh-mdm-ui `src/views/micro/config/configcenter/`（配置项管理 + 变更历史查看），菜单需在权限系统配置
7. **client/manager 共用类型**：`ConfigType`/`ConfigSnapshot`/`ConfigRefreshEvent`/`ConfigSnapshotHolder` 位于 client 包，manager 经依赖 client 直接复用；快照与 PropertySource 中的值均为 String，`ConfigApi` 类型解析失败抛 `ValidationException`
8. **启动容错**：`spring.datasource.url` 缺失或 JDBC 异常均 `log.warn` 跳过注册，配置中心缺失不阻断宿主启动（此时 `@Value` 回退 application.yml 原有解析）

**最后更新时间**: 2026-12-21
