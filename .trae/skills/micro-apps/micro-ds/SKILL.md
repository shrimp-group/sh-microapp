---
name: micro-ds
description: 动态数据源模块——涉及多数据源按编码路由、数据源维护（连接信息/只读/状态）编码时调用。
---

# micro-ds 动态数据源

## 模块定位

两级模块（父 `micro-ds` 聚合）：`micro-ds-client`（运行时，使用方唯一依赖，对数据库仅读取 `ds_source`）+ `micro-ds-manager`（维护端，依赖 client，API 前缀 `/micro-ds`）。底层 baomidou dynamic-datasource starter，无注解路由；整体替代 sh-dynamicdb（宿主不得同时引入 sh-dynamicdb/micro-dbview）。详细知识见 [micro-ds/AGENTS.md](../../../../micro-ds/AGENTS.md) 与 [.trae/specs/design-dynamic-datasource-module/spec.md](../../../specs/design-dynamic-datasource-module/spec.md)。

## client 公共 API（`com.wkclz.micro.ds.client.api.DsApi`）

```java
<T> T use(String dsCode, Supplier<T> action)   // 有返回值，action 同步执行
void use(String dsCode, Runnable action)       // 无返回值
void refresh(String dsCode)                    // 数据源变更后：活跃池失效，引用归零销毁重建
List<DsOptionDto> options()                    // 启用中的数据源（dsCode/dsName/readonly）
boolean pooled(String dsCode)                  // 当前实例是否已建池
```

## manager REST 端点（前缀 `/micro-ds`）

| 方法 | 路径 | 请求 | 响应 |
|------|------|------|------|
| GET | `/source/page` | `DsSourcePageReq`（current/size/keyword/status/readonly） | `PageData<DsSourcePageResp>`（含 pooled，不含密码） |
| GET | `/source/info` | `DsSourceInfoReq(id)` | `DsSourceResp`（含 jdbcUrl/connectParams/hasPassword） |
| GET | `/source/options` | — | `List<DsSourceOptionResp>` |
| POST | `/source/create` | `DsSourceCreateReq`（dsCode 留空自动生成，密码必填） | `DsSourceCreateResp(id, dsCode)` |
| POST | `/source/update` | `DsSourceUpdateReq`（id+version，无 dsCode，密码留空不改） | `Void` |
| POST | `/source/remove` | `DsSourceRemoveReq(id/ids)` | `Integer` |
| POST | `/source/test` | `DsSourceTestReq`（id 可选 + 表单字段） | `DsSourceTestResp(success, message, costMs)` |

## 路由语义要点

1. 唯一路由入口 `DsApi.use`，嵌套后进先出；未包裹的调用路由主库
2. 无效编码（空/不存在/停用/建池失败）抛 `ValidationException`，不回退主库
3. 事务内切换数据源 fail-fast：活跃事务且当前 key 与目标不同即抛异常
4. 只读强制双保险：连接会话 `transaction_read_only=1` + MyBatis `Executor.update` 拦截
5. 懒建池 + 引用计数 + 空闲回收（`idle-seconds` 阈值，0 不回收）；并发首访仅建池一次

## 配置项

| 配置 | 默认 | 说明 |
|------|------|------|
| `micro-ds.aes-key` | 无 | 密码加解密口令（密文 `ENC(...)`），未配置明文 |
| `micro-ds.idle-seconds` | 600 | 空闲回收阈值（秒），0 不回收 |
| `micro-ds.evict-interval-seconds` | 60 | 回收扫描间隔（秒） |
| `micro-ds.code-prefix` | `ds_` | manager 自动生成编码前缀 |
| `spring.datasource.dynamic.druid.*` | starter 默认 | 动态池全局参数 |
