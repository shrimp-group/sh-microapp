# micro-dbview 模块开发指南

## 模块概述

`micro-dbview` 是数据库管理工具微应用模块，支持管理多个 MySQL 数据库，提供表结构查看、索引查看、SQL 执行、表结构变更等功能。

| 属性 | 值 |
|------|------|
| API 前缀 | `/micro-dbview` |
| 核心依赖 | sh-mybatis, sh-redis, micro-ds-client |

## 核心能力

| 功能 | 说明 |
|------|------|
| 数据源路由 | 数据源统一来源于 micro-ds（ds_source 单点维护），目标库操作经 DsApi 按 ds_code 路由 |
| 元数据查询 | 数据库/表/字段/索引列表、建表 DDL 查看 |
| SQL 执行 | 分级权限控制、危险操作检测、结果集限制、执行历史 |
| DDL 操作 | 表单驱动的表结构变更（8 种 DDL + 预览） |
| SQL 提示 | 后端元数据 API 供前端 Monaco Editor 实现补全 |
| 结构对比 | 双数据源/DDL 文本对比、属性开关、差异清单、统一 DDL 生成（PER_TABLE/PER_CHANGE 粒度） |

## 数据库表

| 表名 | 说明 |
|------|------|
| `dbview_datasource_permission` | 数据源权限映射（用户+ds_code → READ_ONLY/READ_WRITE/DDL） |
| `dbview_sql_history` | SQL 执行历史记录（含 ds_code） |

## 权限等级

| 等级 | 标识 | 允许的 SQL 类型 |
|------|------|----------------|
| 只读 | READ_ONLY | SELECT, SHOW, DESC, EXPLAIN |
| 读写 | READ_WRITE | READ_ONLY + INSERT, UPDATE, DELETE |
| DDL | DDL | READ_WRITE + ALTER, CREATE, DROP, RENAME |

## 配置项

| 配置键 | 默认值 | 说明 |
|--------|--------|------|
| `sh.dbview.max-rows` | 1000 | SQL 查询默认最大行数 |
| `sh.dbview.max-rows-limit` | 10000 | SQL 查询最大行数上限 |
| `sh.dbview.sql-timeout-seconds` | 30 | SQL 执行超时时间 |
| `sh.dbview.metadata-cache-ttl` | 300 | 元数据缓存 TTL（秒） |
| `sh.dbview.history-retain-days` | 30 | 执行历史保留天数 |

## API 路由

数据源下拉选项与数据源维护统一使用 micro-ds 维护端（`GET /micro-ds/source/options`、`/micro-ds/source/*`），dbview 不提供 /datasource/* 端点。

### 权限管理 `/micro-dbview/permission/*`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /permission/page | 分页查询 |
| POST | /permission/create | 新增 |
| POST | /permission/update | 更新 |
| POST | /permission/remove | 删除 |
| GET | /permission/my-permissions | 当前用户权限 |

### 元数据查询 `/micro-dbview/metadata/*`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /metadata/schemas | 数据库列表 |
| GET | /metadata/tables | 表列表 |
| GET | /metadata/table-detail | 表详情 |
| GET | /metadata/columns | 字段列表 |
| GET | /metadata/indexes | 索引列表 |
| GET | /metadata/table-ddl | 建表 DDL |
| POST | /metadata/refresh-cache | 刷新缓存 |

### SQL 执行 `/micro-dbview/sql/*`

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /sql/execute | 执行 SQL |
| GET | /sql/history/page | 执行历史分页 |

### DDL 操作 `/micro-dbview/ddl/*`

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /ddl/add-column | 添加字段 |
| POST | /ddl/drop-column | 删除字段 |
| POST | /ddl/modify-column | 修改字段 |
| POST | /ddl/add-index | 添加索引 |
| POST | /ddl/drop-index | 删除索引 |
| POST | /ddl/rename-table | 重命名表 |
| POST | /ddl/comment-table | 修改表注释 |
| POST | /ddl/comment-column | 修改字段注释 |
| POST | /ddl/preview | DDL 预览 |
| POST | /ddl/execute-ddl | 执行 DDL 字符串（预览确认后执行） |

### 结构对比 `/micro-dbview/diff/*`

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /diff/execute | 执行表结构对比（base=基准侧，other=对比侧；交换两侧重调即反转同步方向） |

对比源类型：`DATASOURCE`（datasourceId + schemaName，tableName 可选）与 `DDL_TEXT`（ddlText，DDL 文件由前端读取内容传入）。响应含差异清单 diffResult 与统一 DDL syncDdls。对比属性全部可通过 `options` 开关（见 `DiffOptions`），DDL 粒度 `PER_TABLE`/`PER_CHANGE`。

## 交互工作流

用户通过以下步骤完成表结构浏览与变更：

```
步骤 1：选择数据源 → GET /micro-ds/source/options（micro-ds 维护端）
步骤 2：浏览表列表 → GET /metadata/tables?dsCode=ds_x
步骤 3：查看表详情 → GET /metadata/table-detail?dsCode=ds_x&tableName=xxx
步骤 4：查看建表语句 → GET /metadata/table-ddl?dsCode=ds_x&tableName=xxx
步骤 5：查看字段详情 → GET /metadata/columns?dsCode=ds_x&tableName=xxx
步骤 6：调整字段 → POST /ddl/preview 生成 DDL 预览
步骤 7：执行变更 → POST /ddl/execute-ddl 执行确认后的 DDL
```

**DDL 预览与执行闭环**：`preview` 生成 DDL → 用户确认 → `execute-ddl` 执行 DDL 字符串，确保预览和执行一致。执行成功后自动刷新元数据缓存。

**COMMENT_COLUMN 自动补全**：修改字段注释时，若未提供 columnType，后端自动从元数据获取当前字段类型和 nullable 属性，生成完整 MODIFY COLUMN 语句。

## 目标库路由说明

对目标库的全部操作统一经 micro-ds `DsApi` 路由：`DbviewConnectionService.execute(dsCode, action)` 内以 `dsApi.use(dsCode, ...)` 包裹，连接取自 `@Primary` 路由数据源（DynamicRoutingDataSource），在路由作用域内使用并归还。连接池懒建/空闲回收/变更刷新由 micro-ds 池管理负责；只读数据源由 ds 会话级只读（MySQL `transaction_read_only=1`）兜底拒绝写操作，dbview 自身权限分级仍先行校验。dbview 自身 Mapper（dbview_* 表）不经 use 包裹，按 ds 默认行为路由主库。

## 部署与迁移

- 部署前置：宿主主库需已建 `ds_source` 表（见 micro-ds-client/docs/ddl.sql），数据源在 micro-ds 维护端录入
- 存量迁移：原 dbview_datasource 配置与授权关系不自动迁移，执行 [docs/ddl.sql](docs/ddl.sql) 完成表结构切换后，在 ds 维护端重新录入数据源并按新 ds_code 重新授权

## 安全设计

- 密码由 micro-ds 托管（`micro-ds.aes-key` 加密，`ENC(...)` 密文存 ds_source），dbview 不持有密码
- SQL 执行权限分级控制
- 危险 SQL 检测（UPDATE/DELETE 无 WHERE、DROP TABLE、TRUNCATE）
- 结果集行数限制（默认 1000，上限 10000）
- 禁止一次执行多条 SQL

## 表结构对比

核心实现在 `utils/schemadiff` 包，纯静态、零 Spring/三方依赖，整包拷贝即可移植：

- `DdlParseUtil`：MySQL CREATE TABLE 文本解析 → `Map<表名, TableStructure>`；数据源侧经 `SHOW CREATE TABLE` 走同一解析路径
- `SchemaDiffUtil`：`diff`（差异清单，属性开关见 `DiffOptions`）+ `generateSyncDdl`（统一 DDL：ALTER 按表聚合或逐项单步、新表输出原文 CREATE TABLE、缺表 DROP 受 dropMissingTable 控制）
- 本地 main 使用：`SchemaDiffUtil.diff(DdlParseUtil.parse(a), DdlParseUtil.parse(b), new DiffOptions())`
- 同步方向：diff 的第一个参数为基准侧；前端交换 base/other 重调即反转方向
