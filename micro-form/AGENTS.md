# micro-form 模块开发指南

## 模块概述

micro-form 是 sh-microapp 微应用集合中的动态表单引擎模块，提供"定义 → 渲染 → 数据采集"全托管能力：表单定义（版本状态机 + 字段设计）、客户端渲染查询、数据实例 JSON 宽表存储与查询。接口参数校验域（原 FormRuleAop / 验证器体系 / 规则四级表）已于 2026-12-30 整体拆分至独立模块 **micro-validate**。

- **GroupId**: `com.wkclz.microapp`
- **ArtifactId**: `micro-form`
- **API 前缀**: `/micro-form`
- **管理端前端**: `D:\code\sh-demo-ui\sh-form-ui`（appCode=form，四页面 + 设计器）

## 架构设计

```
FormInfoRest / FormVersionRest / FormFieldRest / FormDataRest   （管理端 15 端点）
CommonFormRest                                              （客户端 3 端点）
    ↓
FormInfoService / FormVersionService / FormFieldService / FormDataService
    ↓                                   ↓
FormCache（form_code → 当前发布版本+字段集）   FieldValidator（提交校验，fail-fast）
（Redis 时间戳 sh:micro:form:cache:time
  + 本地 Map，12s 轮询 + 5s 防抖）
    ↓
FormInfoMapper / FormVersionMapper / FormFieldMapper / FormDataMapper
（form_info / form_version / form_field / form_data）
```

## 目录结构

```
src/main/java/com/wkclz/micro/form/
├── FormAutoConfig.java                    # 自动配置（@ComponentScan + @MapperScan）
├── bean/
│   ├── dto/                               # FormCacheDto（缓存快照）/ FormDataDto（数据分页查询）
│   ├── entity/                            # FormInfo / FormVersion / FormField / FormData
│   ├── enums/                             # FormStatusEnum / VersionStatusEnum / FieldTypeEnum
│   ├── req/                               # 管理 + 客户端 Req（FieldSaveReq / DataSubmitReq 等）
│   └── resp/                              # FormInfoResp / VersionResp / DataInfoResp / CommonFormDetailResp
├── cache/
│   └── FormCache.java                     # 表单发布缓存（sh:micro:form:cache:time）
├── helper/
│   └── FieldValidator.java                # 提交数据服务端权威校验器
├── mapper/                                # 4 个 Mapper（驼峰自动映射）
├── rest/
│   ├── Route.java                         # 路由常量（@Router 注解）
│   ├── FormInfoRest.java                  # 表单管理
│   ├── FormVersionRest.java               # 版本状态机
│   ├── FormFieldRest.java                 # 字段设计
│   ├── FormDataRest.java                  # 数据实例管理
│   └── CommonFormRest.java                # 客户端接入
├── service/                               # FormInfoService / FormVersionService / FormFieldService / FormDataService
└── utils/
    └── JsonUtils.java                     # Jackson 3 共用 ObjectMapper（解析失败回退空值）

resources：META-INF/spring/...AutoConfiguration.imports、mapper/*.xml、sql/micro-form-ddl.sql
```

## API 端点清单（前缀 `/micro-form`，共 18 个：管理端 15 + 客户端 3）

| 分组 | 方法 | 路径 | 说明 |
|------|------|------|------|
| 表单管理 | GET | `/form/info/page` | 表单分页 |
| 表单管理 | GET | `/form/info/detail` | 表单详情 |
| 表单管理 | POST | `/form/info/create` | 创建表单，自动产生 v1 草稿 |
| 表单管理 | POST | `/form/info/update` | 更新表单（改名/启停，编码不可变更），变更后广播缓存刷新 |
| 表单管理 | POST | `/form/info/remove` | 删除表单（有数据实例禁删），级联删除字段集与全部版本 |
| 版本管理 | GET | `/form/version/page` | 版本分页（业务版本号倒序） |
| 版本管理 | GET | `/form/version/info` | 版本详情（含字段集，历史版本查看共用） |
| 版本管理 | POST | `/form/version/create` | 开新草稿（version=max+1，同一表单同时仅一个 DRAFT） |
| 版本管理 | POST | `/form/version/publish` | 发布（仅 DRAFT，CAS 状态流转） |
| 版本管理 | POST | `/form/version/remove` | 删除版本（仅 DRAFT，有数据禁删） |
| 字段设计 | GET | `/form/field/list` | 按版本查询字段集（sort 排序） |
| 字段设计 | POST | `/form/field/save` | 字段集整版保存（仅 DRAFT 可写） |
| 数据实例 | GET | `/form/data/page` | 数据分页（formCode 必选 + version/提交人/时间范围可选） |
| 数据实例 | GET | `/form/data/info` | 数据详情（含该版本字段元数据） |
| 数据实例 | POST | `/form/data/remove` | 数据实例逻辑删除 |
| 客户端 | GET | `/common/form/page` | 启用中表单分页 |
| 客户端 | GET | `/common/form/detail` | 渲染定义（当前 PUBLISHED 版本 + 字段集） |
| 客户端 | POST | `/common/form/data/submit` | 数据提交（服务端权威校验，入库绑定发布版本） |

> 已删除：`/form/db/columns`、`/common/form/list`（调整为 `/common/form/page`）、`/common/form/rule` 与全部 `/form/rule*`（迁至 micro-validate）。

## 核心机制

### 版本状态机（DRAFT / PUBLISHED / ARCHIVED）

- 发布前置校验：字段数 ≥1 且 field_code 唯一
- 发布为 CAS 条件更新（仅 DRAFT→PUBLISHED，0 行即并发流转被拒），记录 publish_time/publish_by；旧 PUBLISHED 自动转 ARCHIVED；主表 current_version 更新；clearCache 广播刷新
- 编辑已发布表单须显式"开新草稿"（version=max+1）；同一表单同时仅一个 DRAFT
- 仅 DRAFT 可删除；存在 form_data 记录的版本禁删；表单删除要求无任何数据实例，无数据时级联清理字段集与全部版本

### 字段集整版保存

- 仅 DRAFT 版本可写（PUBLISHED/ARCHIVED 拒绝）
- 事务内按提交数组全量替换（先删后批插，含 sort），field_code 组内唯一
- DRAFT 保存不影响发布缓存，无需广播刷新

### 提交校验（FieldValidator，fail-fast 返回首个错误）

- 校验顺序：逐字段（必填 → 类型 → props 约束 → 选项合法性），最后 schema 外未知字段拒绝
- required 1/0：空值先走必填判断，非必填空值跳过后续校验
- 类型检查：INPUT/TEXTAREA=字符串、NUMBER=数字、DATE=yyyy-MM-dd（严格）、DATETIME=yyyy-MM-dd HH:mm:ss（允许秒省略）、SWITCH=布尔或 0/1、SELECT/RADIO=单值、CHECKBOX=数组
- props_json 约束：maxLength（字符串长度）、pattern（正则全匹配）、min/max（NUMBER）、options=[{value,label}]（静态选项值域，CHECKBOX 逐项、SELECT/RADIO 单值）
- 仅 dict_type 无静态 options 时不校验值域（字典数据级关联 micro-dict，P1 边界）；props_json 解析失败按无约束处理
- 错误信息展示名：label 优先，缺省回退 fieldCode

### 数据实例 JSON 宽表

- data_json 为 `{"fieldCode": value}` 的 JSON 字符串（Jackson 3 序列化）
- 每条数据绑定提交时刻的 PUBLISHED 版本号；提交人/提交时间复用 create_by/create_time
- 管理端分页 formCode 必选、提交时间倒序；详情返回数据 + 字段元数据（供前端按 label 渲染）

### FormCache（缓存热更新）

- 缓存 form_code → 当前 PUBLISHED 版本号 + 字段集快照（仅 ENABLED 且已发布表单；未命中即表单不存在/停用/无发布版本）
- Redis key（`sh:micro:form:cache:time`）存刷新时间戳，本地静态 Map 存数据；`@Scheduled(fixedDelay=12s, initialDelay=32s)` 轮询比对，init() 内置 5 秒防抖
- clearCache() 写 Redis 时间戳（1 分钟过期）→ 本实例立即生效，其他实例 12 秒内轮询生效

## 数据库表（resources/sql/micro-form-ddl.sql）

| 表名 | 实体 | 关键列 | 说明 |
|------|------|--------|------|
| `form_info` | FormInfo | form_code（UK 含 deleted）、form_name、form_status（ENABLED/DISABLED）、current_version | 表单主表，current_version 未发布为 0 |
| `form_version` | FormVersion | form_code、form_version（业务版本号列，UK：form_code+form_version+deleted）、version_status、publish_time、publish_by | 版本子表；框架乐观锁占用标准列 `version`，业务版本列物理名为 **form_version**；JSON 契约层（Req/Resp）字段名仍为 `version` |
| `form_field` | FormField | form_code、form_version、field_code（UK 四元组含 deleted）、field_name、field_type、label、placeholder、required、default_value、dict_type、props_json | 字段随版本存储 |
| `form_data` | FormData | form_code、form_version、data_json（longtext） | 数据实例，提交人/时间复用 create_by/create_time |

均含 BaseEntity 标准字段（tenant_code/sort/审计字段/version/deleted）。旧表 form / mdm_form / mdm_form_item 弃用，删表语句以注释附于 DDL 脚本尾部。

## 依赖关系

- **sh-redis**（模块自持）：StringRedisTemplate（缓存时间戳）
- **sh-mybatis / sh-web**：父 pom 统一公共依赖（BaseEntity、R、BaseService、PageQuery、RemoveReq）
- sh-core / sh-tool 经依赖传递引入（ValidationException、IdentityContext、BeanUtil）

模块间依赖：sh-microapp 内无其他 micro-* 模块引用 `com.wkclz.micro.form`；`form_field.dict_type` 业务上关联 micro-dict 字典类型，为数据级引用非代码依赖。

## 开发注意事项

1. **宿主接入方式**：宿主/小程序只需对接客户端 3 端点（`/common/form/page`、`/common/form/detail`、`/common/form/data/submit`）；管理端页面由 sh-form-ui 承接
2. **props_json 格式**：JSON 对象，键 maxLength/min/max/pattern/options，options 为 `[{value,label}]` 数组；required 为 1/0
3. **缓存生效延迟**：多实例下变更后 ≤12 秒生效（本实例立即生效）；detail 与 submit 均走 FormCache，表单更新/删除后 Rest 层调用 clearCache
4. **业务版本列名**：form_version/form_field/form_data 的业务版本列物理名为 form_version（`version` 列为框架乐观锁），接口层字段名统一为 version，Mapper XML 使用驼峰自动映射不写 AS 别名
5. **接口参数校验已迁出**：原 `/micro-form/form/rule*`、`/common/form/rule` 端点及 FormRuleAop/验证器体系/规则四级表已整体迁至 micro-validate（包 `com.wkclz.micro.validate`、表名 validate_*、前缀 `/micro-validate`），宿主需同步切换依赖与数据

---

**最后更新时间**: 2026-12-30
