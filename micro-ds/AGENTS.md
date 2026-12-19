# micro-ds 模块开发指南

## 模块概述

micro-ds 是 sh-microapp 微应用集合中的动态数据源模块，底层使用 baomidou dynamic-datasource starter，**不使用注解路由**（无 @DS/@DSTransactional），数据源仅在调用时按编码动态指定。整体替代 sh-dynamicdb，数据源无效时抛异常，绝不路由默认数据源。

- **GroupId**: `com.wkclz.microapp`
- **父工程**: `micro-ds`（聚合，无代码）
- **二级模块与依赖方向**: `micro-ds-manager → micro-ds-client → baomidou starter / sh-mybatis / sh-tool / sh-web`（client 不依赖 manager）
  - `micro-ds-client`：包 `com.wkclz.micro.ds.client`，运行时多数据源能力，对数据库仅具备读取 `ds_source` 的功能；使用方唯一依赖
  - `micro-ds-manager`：包 `com.wkclz.micro.ds.manager`，API 前缀 `/micro-ds`，数据源信息维护，变更后调用 client 刷新活跃池
- **数据表**: `ds_source`（主库）
- **设计文档**: `.trae/specs/design-dynamic-datasource-module/spec.md`

替代 sh-dynamicdb 的说明与互斥约束：

* micro-ds 上线后 sh-dynamicdb 进入待废弃状态；其唯一依赖方 micro-dbview 需另行迁移（迁移不在本模块范围），迁移完成后再删除 sh-dynamicdb
* micro-ds-client 与 sh-dynamicdb 都会装配 `@Primary DynamicRoutingDataSource`，同一宿主**不得同时引入** sh-dynamicdb 或 micro-dbview

## 架构设计

```
sh-mdm-ui 管理页（数据源管理）
    ↓ REST /micro-ds/source/*
micro-ds-manager（维护端）
    DsSourceRest → DsSourceService / DsConnectionService / DsCodeHelper
    （CRUD · 编码生成 · 密码加密 · 测试连接）
    │ 变更后调用 client.refresh(dsCode)
    ↓ 依赖
micro-ds-client（使用方唯一依赖）
    业务代码：dsApi.use("order_db", () -> mapper.xxx())
        ↓
    DsApi（校验编码 → 事务检查 → acquire → push/poll → release）
        ├─ DsPoolManager（池注册表：懒建池（异步 + 限时等待）/ 引用计数 / 失效 / 失败冷却 / 容量上限 LRU / 空闲回收 / refresh）
        │     └─ DsSourceLoader（编码 → 主库 ds_source 只读查询 → 解密 → URL 组装 → DataSourceProperty）
        │           └─ DefaultDataSourceCreator（Druid 建池）
        └─ DynamicRoutingDataSource（@Primary，strict=true，主库为 primary）
              ▲ DsReadOnlyInterceptor（只读数据源写操作 → 异常）
```

### 内核装配（client，`DsRoutingConfig`）

| Bean | 说明 |
|------|------|
| `dataSource` | 主库 Druid 池，按 `spring.datasource.*` 建池并绑定 `spring.datasource.druid.*`，宿主已定义同名 bean 时不创建 |
| `dsPrimaryDataSourceProvider` | 将主库 bean 注册为路由的 primary（key 取 `spring.datasource.dynamic.primary`，默认 `master`） |
| `dynamicRoutingDataSource` | `@Primary` 路由数据源，启动仅注册主库；`strict=true`，key 未命中抛 `CannotFindDataSourceException`，不回退主库 |
| `dsPropertiesCustomizer` | 强制 `strict=true`、`aop.enabled=false`（`LOWEST_PRECEDENCE`，晚于宿主 customizer） |

装配要点：

1. `DsClientAutoConfig` 以 `@AutoConfigureBefore(DynamicDataSourceAutoConfiguration)` + `@Import(DsRoutingConfig)` 装配：Spring Framework 7 将扫描出的配置类 @Bean 定义推迟到全部自动配置之后，仅靠扫描会使 baomidou 的同名 routing 抢先注册为主库 bean。
2. 注解 AOP 由 `DsEnvironmentPostProcessor`（`META-INF/spring.factories` 注册）以最高优先级属性强制 `spring.datasource.dynamic.aop.enabled=false`：baomidou advisor 的开关条件读取 Environment，属性 Bean 上的 `aop.enabled` 不参与判定。
3. baomidou `DruidConfig` 默认不设置 `testWhileIdle`/`validationQuery`；Druid 对 MySQL 驱动自动安装 `MySqlValidConnectionChecker`（ping 校验），未设置 `validationQuery` 不会报错，故 client 不补默认值。
4. 连接池参数取 `spring.datasource.dynamic.druid.*`（baomidou 全局配置），主库参数取 `spring.datasource.druid.*`。

### 路由入口与池生命周期（client）

| 方法 | 说明 |
|------|------|
| `<T> T use(String dsCode, Supplier<T> action)` / `void use(String dsCode, Runnable action)` | 唯一路由入口：编码为空抛 `ValidationException`；线程存在活跃事务且当前路由 key 与目标不同抛 `ValidationException("事务内禁止切换数据源: a -> b")`；`acquire` 取池引用 → `push(dsCode)` → 同步执行 action → `finally` 中 `poll()` 并释放引用。action 异常 `log.error` 后原样抛出 |
| `void refresh(String dsCode)` | 数据源信息变更后调用：标记活跃池失效，引用归零即销毁，下次使用按最新信息重建（进程内调用） |
| `List<DsOptionDto> options()` | 启用中的数据源选项（dsCode/dsName/readonly），按 sort 排序 |
| `boolean pooled(String dsCode)` | 当前实例是否已建池 |

池注册表 `DsPoolEntry{dsCode, dataSource, readonly, lastAccessTime, refCount, stale}`（`DsPoolManager`），所有条目操作在按编码的锁内执行（锁对象随销毁清理，进入后复核锁归属并重试，杜绝并发重复建池）：

| 操作 | 语义 |
|------|------|
| `acquire(code)` | 冷却检查 → 未失效引用 +1；已失效销毁旧池重建；不存在则容量检查（超限先 LRU 淘汰）→ 提交异步建池任务并限时等待。建池任务在专用 daemon 线程池（`ds-create-%d`，固定 4 线程）执行：查库 → 建池 → 注册条目（引用 0，等待方取得结果后计入引用）；等待超时抛异常但任务继续，完成后后续访问复用结果（同编码并发首访经 pendingCreates 共享同一次建池）；等待被中断恢复中断标记并抛异常，任务不取消 |
| `release(entry)` | 引用 -1；已失效且引用归零则销毁 |
| `refresh(code)` | 标记 stale，引用归零立即销毁；在途操作在旧池上正常完成 |
| 失败冷却 | 仅建池阶段（`createDataSource`）失败记录冷却起点（编码缺失等校验失败不冷却，避免新建编码立即使用被误伤）；冷却期内 acquire 快速抛异常（含剩余时长），不查库不建池；冷却结束恢复正常流程，建池成功即清除冷却记录；`failure-cooldown-seconds=0` 关闭 |
| 容量上限 | 提交建池前检查：`pools + pendingCreates ≥ max-active-data-sources` 时在 refCount=0 条目中淘汰 lastAccessTime 最小者（受害条目锁内复核后销毁，log.info 含编码）；全部在途抛异常；被淘汰池再次 use 自动重建；`max-active-data-sources=0` 无上限（主库不在注册表，天然豁免） |
| 空闲回收 | daemon 调度线程（`ds-evict`）按 `micro-ds.evict-interval-seconds` 扫描，销毁 `refCount=0` 且空闲超过 `micro-ds.idle-seconds` 的条目；`idle-seconds=0` 不启动 |

无效数据源处理矩阵（均不路由默认数据源）：

| 场景 | 行为 |
|------|------|
| 编码为空 / 与主库路由 key（默认 `master`）相同 | `ValidationException`，不触碰上下文 |
| 编码不存在 / 已停用 / 已删除 | `ValidationException("数据源[x]不存在或已停用")`，不建池、不压栈 |
| 建池失败（网络/密码错误） | 异常透传（日志含编码），不压栈，注册表无残留；进入失败冷却，冷却期内快速失败 |
| 池已回收（空闲超时） | 下次 `use` 自动重建 |
| 绕过 `DsApi` 直接 `push` 未建池的 key | strict 模式抛 `CannotFindDataSourceException` |

### 数据源信息加载与只读强制（client）

* `DsSourceLoader`：经只读 Mapper `DsSourceReadMapper`（不继承 BaseMapper，XML 字段依赖宿主全局驼峰转换映射，不加 AS 别名）查主库 `ds_source`，查询前暂存并清空路由栈、查询后按原顺序恢复（嵌套切换时避免串库）；`toProperty` 转建池属性（poolName=编码、密码解密、`buildUrl`、驱动取 `DsTypeEnum`）
* `DsJdbcUrlHelper`：`{DsTypeEnum.urlPrefix}host:port/db?k=v`，参数按顺序追加且 key/value URL 编码；只读 MySQL 数据源追加 `sessionVariables=transaction_read_only=1`（已有 sessionVariables 时用户值在前逗号合并）；参数名重复/为空、JSON 非法、数据库类型不在 `DsTypeEnum` 内抛 `ValidationException`
* `DsPasswordHelper`：使用 sh-spring `ConfigCryptoHelper`（AES-GCM，密文 `ENC(...)`，`micro-ds.aes-key` 作口令）；未配置密钥时原样返回并 `log.warn` 一次；已配置时非 `ENC(...)` 的历史明文同样原样返回
* `DsReadOnlyInterceptor`：`@Intercepts` MyBatis `Executor.update`，当前路由 key 对应池只读 → `ValidationException("数据源[x]为只读，禁止写操作")`，SQL 不下发；主库与未建池 key 放行。对池注册表使用 `ObjectProvider` 延迟获取（避免 SqlSessionFactory 装配期循环依赖）
* 只读数据源另有会话级只读（连接建立即 `transaction_read_only=1`），绕过 MyBatis 的写法被数据库拒绝

### 跨线程上下文传递（client）

* `DsContextAccessor`：路由栈以 Micrometer `ThreadLocalAccessor` 注册（key `sh.datasource`，常量归集 `DsConstants`），value 为整栈快照（栈顶在前 List）：`getValue` 取出整栈供快照（空栈返回 null）、`setValue` 清空后按原顺序压入（后进先出语义不变）、`reset` 清空；随 client 自动装配注册（同 key 重复注册由 ContextRegistry 替换防重），`@PreDestroy` 注销（同 key 已被顶替时跳过，不误删他人注册）
* 与 sh-core `IdentityContext`（key `sh.identity`）同机制：sh-web `ContextPropagationConfig` 已为 Boot task executor（线程池/虚拟线程）注册 `ContextPropagatingTaskDecorator`，@Async / executor 任务提交时自动快照、执行前恢复、执行后清理——异步任务内直接执行 Mapper 即路由外层数据源，无需在任务内部重复 `use`
* 未开启 `use` 的线程快照为空，异步线程恢复后路由主库，不误路由
* 自建线程池沿用框架既有约定：任务用 `ContextSnapshot.wrap(runnable)` 包装后上下文正确传递，client 不额外封装
* baomidou 4.6.0 的 `DynamicDataSourceContextHolder` 仅公开 `peek/push/poll/clear`，整栈快照经"peek+poll 取出 → 逆序 push 恢复"实现；`DsSourceLoader` 主库查询挂起路由共用同一实现（`captureStack`/`restoreStack`）

### 数据源维护（manager）

编码规则（`DsSourceService.resolveCode` + `DsCodeHelper`）：

* 格式 `^[A-Za-z][A-Za-z0-9_-]{1,63}$`，trim 后校验，大小写敏感
* 留空自动生成：`micro-ds.code-prefix`（默认 `ds_`）+ 6 位随机码（小写字母数字，去除易混淆 o/l/0/1），唯一性冲突重试最多 5 次后报错
* 唯一性检查含已逻辑删除记录（冲突报"编码已存在"）；与路由数据源已注册 key（含主库 `master`）冲突直接拒绝；落库唯一索引冲突（并发）转 `ValidationException`；编码创建后不可修改

其他约束：写操作（create/update/remove）`@Transactional(rollbackFor = Exception.class)`；update/remove 依赖 id/version 乐观锁；remove 依赖 `@AtLeastOneNotNull(id, ids)`；端口 1~65535；连接参数经 `DsJdbcUrlHelper.buildUrl` 校验后以 JSON 落库，不落 jdbcUrl；所有 Resp 不回传 password。

## 目录结构

```
micro-ds/
├── pom.xml                                  # 聚合
├── micro-ds-client/
│   ├── docs/ddl.sql
│   └── src/main/java/com/wkclz/micro/ds/client/
│       ├── DsClientAutoConfig.java
│       ├── api/DsApi.java                   # 路由入口 use/refresh/options/pooled
│       ├── bean/
│       │   ├── constant/DsConstants.java   # 建池线程池/线程名、aes-key 属性源名称等常量
│       │   ├── dto/                         # DsParam / DsOptionDto
│       │   ├── entity/DsSource.java
│       │   └── enums/                       # DsTypeEnum（urlPrefix/driverClassName）/ DsStatusEnum / DsReadonlyEnum
│       ├── config/                          # DsClientConfig / DsRoutingConfig / DsPrimaryDataSourceProvider / DsEnvironmentPostProcessor / DsAesKeySourceChecker / DsContextAccessor
│       ├── helper/                          # DsJdbcUrlHelper / DsPasswordHelper
│       ├── interceptor/DsReadOnlyInterceptor.java
│       ├── mapper/DsSourceReadMapper.java   # XML: resources/mapper/DsSourceReadMapper.xml
│       └── service/                         # DsSourceLoader / DsPoolManager / DsPoolEntry
└── micro-ds-manager/
    ├── src/main/java/com/wkclz/micro/ds/manager/
    │   ├── DsManagerAutoConfig.java
    │   ├── bean/req/                        # PageReq/InfoReq/CreateReq/UpdateReq/RemoveReq/TestReq
    │   ├── bean/resp/                       # Resp/PageResp/OptionResp/CreateResp/TestResp（均不回传 password）
    │   ├── config/DsManagerConfig.java      # micro-ds.code-prefix
    │   ├── helper/DsCodeHelper.java         # 编码格式校验 / 6 位随机码
    │   ├── mapper/DsSourceMapper.java       # XML: resources/mapper/DsSourceMapper.xml（selectPageList/selectCountByCode）
    │   ├── rest/                            # Route + DsSourceRest（7 端点）
    │   └── service/                         # DsSourceService（维护 CRUD）/ DsConnectionService（测试连接）
    └── src/test/java/...                    # Service/Rest/Helper/BeanCopy 测试
```

resources：两级模块各自含 `META-INF/spring/...AutoConfiguration.imports` 与 `mapper/*.xml`。

## API 端点清单（manager 维护端）

前缀 `/micro-ds`（`rest/Route` 常量），控制器 `DsSourceRest`，需鉴权：

| 方法 | 路径 | 请求 | 响应 | 说明 |
|------|------|------|------|------|
| GET | `/source/page` | `DsSourcePageReq`（current/size + keyword/status/readonly） | `R<PageData<DsSourcePageResp>>`（DsSourceResp + `pooled`） | keyword 模糊匹配编码/名称，status/readonly 精确，按 sort,id 排序 |
| GET | `/source/info` | `DsSourceInfoReq(id)` | `R<DsSourceResp>` | 不存在抛 `ValidationException` |
| GET | `/source/options` | — | `R<List<DsSourceOptionResp>>`（dsCode/dsName/readonly） | 委托 `DsApi.options()` |
| POST | `/source/create` | `DsSourceCreateReq`（dsCode 可空/dsName/dbType/host/port/databaseName/username/password/connectParams/readonly/status/sort/remark） | `R<DsSourceCreateResp(id, dsCode)>` | 编码留空自动生成；密码必填、encrypt 落库；不建池、不调用 refresh |
| POST | `/source/update` | `DsSourceUpdateReq`（id+version + 同 create 但无 dsCode；password 可空） | `R<Void>` | 密码留空保持原值；成功后 `dsApi.refresh(dsCode)` |
| POST | `/source/remove` | `DsSourceRemoveReq(id/ids)` | `R<Integer>` | 逻辑删除行数；删除后逐个 refresh |
| POST | `/source/test` | `DsSourceTestReq`（id 可选 + 表单字段） | `R<DsSourceTestResp(success, message, costMs)>` | 仅传 id 时取已存密码；临时 Druid 池 `finally` 关闭，不注册路由、不进池注册表 |

`DsSourceResp` 字段：dsCode/dsName/dbType/host/port/databaseName/username/readonly/status/connectParams/jdbcUrl/hasPassword（不含 password）；`pooled` 由 manager 调用 `DsApi.pooled(dsCode)` 回填，仅反映当前实例。

## 接入示例

### 使用方（仅需多数据源能力）

```xml
<dependency>
    <groupId>com.wkclz.microapp</groupId>
    <artifactId>micro-ds-client</artifactId>
</dependency>
```

1. 执行 [micro-ds-client/docs/ddl.sql](micro-ds-client/docs/ddl.sql) 在主库建表 `ds_source`（数据源信息可由维护端录入）
2. 按需配置 `micro-ds.aes-key`（与维护端一致）与 `spring.datasource.dynamic.druid.*`；主库连接配置 `spring.datasource.*` 不变
3. 业务代码按编码路由：

```java
@Resource
private DsApi dsApi;

// 读：路由到 order_db（首次访问自动建池）
List<Order> orders = dsApi.use("order_db", () -> orderMapper.selectList(null));
// 写：数据源须为读写（readonly=0），否则被拦截器拒绝
dsApi.use("order_db", () -> orderMapper.insert(order));
// 数据源信息变更后（如自行改表）：dsApi.refresh("order_db")
// 未包裹 use 的调用仍走主库
// @Async / Boot task executor 任务内直接执行 Mapper，自动路由外层 use 的数据源；自建线程池用 ContextSnapshot.wrap 包装任务
```

### 维护端（需要数据源管理能力）

```xml
<dependency>
    <groupId>com.wkclz.microapp</groupId>
    <artifactId>micro-ds-manager</artifactId>
</dependency>
```

1. manager 自动传递依赖 client，无需重复引入
2. 权限系统配置菜单，sh-mdm-ui 进入"数据源管理"（`src/views/micro/config/ds/`，API 封装 `src/api/micro/config/ds.js`）维护数据源；保存后 client 自动刷新本实例的活跃池

### 约束

* 宿主不得同时引入 sh-dynamicdb 或 micro-dbview（均装配 `@Primary DynamicRoutingDataSource`，会冲突）
* 数据源统一经 `DsApi` 路由，不直接操作 `DynamicDataSourceContextHolder`
* 跨数据源写操作不在同一事务内进行（事务内切换数据源直接抛异常）
* 数据源编码为空/不存在/停用/建池失败一律抛异常，不回退主库

## 数据库表

建表语句见 [micro-ds-client/docs/ddl.sql](micro-ds-client/docs/ddl.sql)，表 `ds_source`：`ds_code`（唯一索引 `uk_ds_code(ds_code, deleted)`）、`ds_name`、`db_type`（默认 MYSQL）、`host`、`port`（默认 3306）、`database_name`、`username`、`password`（配置 `micro-ds.aes-key` 时为 `ENC(...)` 密文）、`connect_params`（JSON 数组，默认 `[]`）、`readonly`（默认 1）、`status`（默认 1）及公共字段。client 读取该表，manager 全权维护。

## 配置项

| 配置 | 所属 | 默认 | 说明 |
|------|------|------|------|
| `micro-ds.aes-key` | client | 无 | 密码加解密口令（client 解密、manager 加密）；未配置则明文；**约定仅经环境变量注入**，装配时检测到其他来源输出 `log.warn`（不阻断） |
| `micro-ds.idle-seconds` | client | 600 | 动态池空闲回收阈值（秒），0 表示不回收（不启动回收线程） |
| `micro-ds.evict-interval-seconds` | client | 60 | 空闲回收扫描间隔（秒） |
| `micro-ds.create-wait-timeout` | client | 5 | 建池限时等待秒数，超时抛异常但建池任务继续；0 表示不限时（同步等待至完成） |
| `micro-ds.failure-cooldown-seconds` | client | 30 | 建池失败冷却秒数，冷却期内快速失败不查库不建池；0 表示关闭熔断 |
| `micro-ds.max-active-data-sources` | client | 64 | 动态池数量上限，达到上限先淘汰无引用且最久未访问的池；0 表示无上限 |
| `micro-ds.code-prefix` | manager | `ds_` | 自动生成编码前缀 |
| `spring.datasource.dynamic.druid.*` | client | starter 默认 | 动态数据源连接池全局参数 |
| `spring.datasource.dynamic.grace-destroy` | client | false | 销毁池时是否等待活跃连接释放 |

主库连接配置 `spring.datasource.*` 不变；`strict` 由 client 强制开启、注解 AOP 强制关闭，均无需配置。

## 测试与覆盖率

- `micro-ds-client` 测试以 `SpringApplicationBuilder` 手动启动 `com.wkclz.micro.ds.testsupport.DsClientTestApplication`（H2 主库 `jdbc:h2:mem:main`，`schema-main.sql` 建 `ds_source` 与路由验证表 `t_item`）。**不能使用 `@SpringBootTest`**：sh-spring 的 `EncryptablePropertySource` 不是 `MapPropertySource`，Boot 4.2 的 `SpringBootTestRandomPortContextCustomizer` 会对其强转失败。
- 动态数据源测试：`testsupport/H2DsSourceLoader`（@Primary，覆盖 `toProperty`，`h2*` 编码指向 H2 内存库，`bad_db` 编码建池必然失败；`load` 计数验证并发仅建池一次），生产代码无测试专用分支。`DsPoolManagerTest` 单上下文覆盖路由内核、只读拦截与旧锁持有者延迟进入的并发窗口（`resolveLock` 为包级钩子）；`DsPoolResilienceTest` 以独立 manager 实例（上下文 Bean 注入 + 包级 `startCreator`）覆盖建池韧性：慢建池超时与结果复用、`create-wait-timeout=0` 同步语义、等待中断、失败冷却快速失败/过期恢复/开关关闭/成功清除、容量上限 LRU 淘汰/全部在途拒绝/0 无上限/淘汰后重建；`DsPoolEvictScheduleTest` 以独立属性启动上下文验证回收线程。
- 配置与装配单测：`DsClientConfigTest`（新增配置默认值与 setter）、`DsAesKeySourceCheckerTest`（MockEnvironment 断言来源告警：未配置/环境变量不告警、配置文件来源告警、`configurationProperties` 适配源跳过；真实上下文行为在 `DsRoutingConfigTest` 补充断言）。
- 跨线程传递测试：`DsContextAccessorTest` 覆盖快照在新线程恢复且 scope 关闭后清理、空栈快照不误路由（恢复后路由主库）、嵌套栈恢复栈序一致（后进先出），以及注册同 key 替换防重与注销时同 key 被顶替跳过。
- `micro-ds-manager` 测试为纯 Mockito / standalone MockMvc 单测（不依赖 Spring 上下文）：Service mock mapper/dsApi/passwordHelper/routingDataSource；测试连接经包级钩子 `createDataSource` 替换临时池，不建真实连接；REST 用 `MockMvcBuilders.standaloneSetup` 覆盖 7 端点参数绑定与校验失败（manager pom 显式依赖 `spring-boot-starter-validation`）；`BeanCopyCoverageTest` 断言 copy 胶水方法。
- 质量门禁 `mvn verify`：checkstyle + 两模块 LINE 覆盖率 100%（`*AutoConfig` 排除），共 109 个测试用例。

## 注意事项

1. **多实例 refresh 为进程内调用**：仅刷新当前实例的活跃池；多实例部署下其他实例依赖空闲回收兜底，变更广播（Redis Pub/Sub）为二期候选
2. **注解 AOP 关闭方式**：@DSTransactional/@DS advisor 的开关条件直接读取 Environment，普通配置属性不生效；client 经 `DsEnvironmentPostProcessor` 以最高优先级属性强制 `spring.datasource.dynamic.aop.enabled=false`，且全链路无注解路由，路由仅经 `DsApi`
3. **只读拦截异常包装**：经 Mapper 调用时异常被 MyBatis 包装为 `MyBatisSystemException → PersistenceException → ValidationException`，sh-web `ErrorHandler` 按原因链还原提示
4. **密码密文 `ENC(...)` 格式**：sh-spring `ConfigCryptoHelper`（AES-GCM），`micro-ds.aes-key` 作口令；未配置密钥时明文原样处理；已配置密钥时历史明文同样原样返回
5. **编码与主库路由 key 相同**（默认 `master`）抛 `ValidationException`，避免覆盖主库池
6. **嵌套与异步**：嵌套 `use` 后进先出；action 在调用线程同步执行；@Async / Boot task executor 的异步线程路由栈自动快照传递（key `sh.datasource`，见"跨线程上下文传递"），自建线程池需用 `ContextSnapshot.wrap` 包装任务；未包裹 `use` 的调用路由主库
7. **建池超时不取消**：`create-wait-timeout` 超时仅当前请求快速失败，建池任务在 `ds-create` 线程池继续执行，最终失败进入冷却、成功则后续访问直接复用
8. **冷却只覆盖建池失败**：`failure-cooldown-seconds` 仅对 `createDataSource` 阶段失败生效；编码不存在/停用等校验失败不冷却，新建编码可立即使用
9. **pooled 仅反映当前实例**：分页/详情回填的 `pooled` 来源于本实例池注册表

**最后更新时间**: 2026-12-19
