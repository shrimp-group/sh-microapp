---
name: micro-config
description: 配置中心模块（两级：client 运行时 + manager 维护）。ConfigApi 编程式取值、@Value 动态刷新（模拟 Apollo）、配置项校验链与变更历史。涉及配置取值、动态配置、配置维护编码时调用。
---

# micro-config 配置中心

## 模块定位

两级模块（父 `micro-config` 聚合）：`micro-config-client`（运行时，使用方唯一依赖：配置快照/`ConfigApi`/`@Value` 动态刷新）+ `micro-config-manager`（维护端，依赖 client，API 前缀 `/micro-config`）。刷新机制：manager 变更落库后仅发进程内信号事件，client 自查 DB 全量重拉快照，另有低频轮询兜底。详细知识见 [micro-config/AGENTS.md](../../../../micro-config/AGENTS.md) 与 [.trae/specs/add-config-center/spec.md](../../../specs/add-config-center/spec.md)。

## client 公共 API（`com.wkclz.micro.config.client.api.ConfigApi`）

```java
String get(String key)                        // key 不存在返回 null
String get(String key, String defaultValue)   // key 不存在返回默认值
String getString(String key, String defaultValue)
Integer getInt(String key)                    // 值为空返回 null，解析失败抛 ValidationException
Long getLong(String key)
Double getDouble(String key)
Boolean getBoolean(String key)                // 仅接受 true/false（忽略大小写）
List<String> getList(String key)              // JSON 类型解析数组，其余逗号分隔 trim；空返回空列表
```

## manager REST 端点（前缀 `/micro-config`）

| 方法 | 路径 | 请求 | 响应 |
|------|------|------|------|
| GET | `/item/page` | `ConfigItemPageReq`（current/size/configKey 模糊） | `PageData<ConfigItemPageResp>` |
| GET | `/item/info` | `IdReq(id)` | `ConfigItemPageResp` |
| POST | `/item/create` | `ConfigItemCreateReq`（configKey 必填，type 默认 STRING） | `ConfigItemCreateResp(id, configKey)` |
| POST | `/item/update` | `ConfigItemUpdateReq`（id+version，configKey 忽略） | `Void` |
| POST | `/item/remove` | `ConfigItemRemoveReq(id)` | `Void` |
| GET | `/history/page` | `ConfigHistoryPageReq`（current/size/configKey 精确） | `PageData<ConfigHistoryPageResp>` |

## 核心机制要点

1. **启动链路**：`spring.factories` 注册 `ConfigEnvironmentPostProcessor` → 经共用加载器 `ConfigSnapshotLoader` 原生 JDBC 读 `spring.datasource.*` 全量拉取 `config_item` 快照 → `ConfigPropertySource`（`microConfigPropertySource`）addFirst → holder 装配时 adopt 活跃值视图 → `@Value` 启动即读 DB（优先级高于 application.yml）
2. **动态刷新**：manager 变更 → afterCommit 仅发布无 payload 信号 `ConfigRefreshEvent`（`ConfigPollingRefresher` 按 `micro-config.refresh-interval` 轮询兜底）→ client `ConfigSnapshotReloader` 查库全量重拉并 diff 变更 keys → `holder.loadAll` → `ConfigRefreshListener` 按 keys 交集对命中注入点（`SpringValue`）`resolveEmbeddedValue` 重解析并反射赋值；删除配置后默认值占位符回退 default；单条失败 log.error 不中断
3. **校验链**（create/update）：非空（nullable=0）→ 正则（verify_regex）→ SpEL 函数（verify_fun，`#value` 引用原值，须返回 `Boolean.TRUE`；StandardEvaluationContext 仅注 `#value`，无 root/bean 解析器）
4. **key 格式** `^[A-Za-z][A-Za-z0-9._-]{1,127}$`；唯一性含已逻辑删除记录；update 合并语义（value 等整表覆盖、type/nullable/sort 留空保持、configKey 忽略）
5. **容错**：`spring.datasource.url` 缺失或 JDBC 异常 log.warn 跳过，不阻断宿主启动；高频取值直读内存快照，无 DB 查询

## 接入方式

```xml
<!-- 使用方：运行时取值 + @Value 动态刷新 -->
<dependency>
    <groupId>com.wkclz.microapp</groupId>
    <artifactId>micro-config-client</artifactId>
</dependency>
<!-- 维护端：自动传递依赖 client -->
<dependency>
    <groupId>com.wkclz.microapp</groupId>
    <artifactId>micro-config-manager</artifactId>
</dependency>
```

```java
@Resource private ConfigApi configApi;
String v = configApi.get("biz.flag", "off");

@Value("${biz.flag:off}")   // 配置变更后自动刷新，无需重启
private String flag;
```

部署：执行 `micro-config/docs/ddl.sql` 建表 `config_item`/`config_history`；前端页面 sh-mdm-ui `src/views/micro/config/configcenter/`（菜单需在权限系统配置）。
