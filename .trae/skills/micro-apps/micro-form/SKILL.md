---
name: "micro-form"
description: "动态表单引擎模块。表单定义+版本状态机+字段设计+数据实例全托管（JSON 宽表、提交 fail-fast 校验）、FormCache 缓存热更新。修改 micro-form 包下代码或对接表单引擎接口时触发。"
---

# Micro-Form 模块

## 1. 适用场景

当用户需要以下操作时触发此 Skill：

- 管理表单定义（FormInfo）：创建（自动 v1 草稿）、改名/启停、删除（有数据实例禁删）
- 版本管理（FormVersion）：开新草稿、发布、版本详情/历史字段查看
- 字段设计（FormField）：整版替换式保存字段集、按版本查询
- 数据实例（FormData）：客户端提交、管理端分页/详情/逻辑删除
- 客户端接入：启用中表单分页、渲染定义查询、数据提交
- 修改 `com.wkclz.micro.form` 包下任何代码
- 排查表单渲染、提交校验、缓存不一致等问题

> 接口参数校验（AOP 规则拦截/验证器体系/规则四级表）已迁至 micro-validate 模块，相关需求参见 `micro-validate/SKILL.md`。

## 2. 架构概览

```
FormInfoRest / FormVersionRest / FormFieldRest / FormDataRest   （管理端 15 端点）
CommonFormRest                                              （客户端 3 端点）
    ↓
FormInfoService / FormVersionService / FormFieldService / FormDataService
    ↓                                   ↓
FormCache（发布缓存热更新）            FieldValidator（提交校验 fail-fast）
    ↓
form_info / form_version / form_field / form_data（4 张表）
```

## 3. 数据模型

| 表 | 关键列 | 说明 |
|----|--------|------|
| form_info | form_code（UK 含 deleted）、form_status（ENABLED/DISABLED）、current_version | 主表；current_version 未发布为 0 |
| form_version | form_code+form_version（UK）、version_status（DRAFT/PUBLISHED/ARCHIVED）、publish_time/publish_by | 业务版本列物理名 form_version（version 列为框架乐观锁）；JSON 契约层字段名仍为 version |
| form_field | form_code+form_version+field_code（UK）、field_type、required、dict_type、props_json | 字段随版本存储；field_type：INPUT/TEXTAREA/NUMBER/DATE/DATETIME/SELECT/RADIO/CHECKBOX/SWITCH |
| form_data | form_code、form_version、data_json | JSON 宽表 `{"fieldCode": value}`；提交人/时间复用 create_by/create_time |

DDL：`micro-form/src/main/resources/sql/micro-form-ddl.sql`（旧表 form/mdm_form/mdm_form_item 删表语句以注释附于尾部）。

## 4. 端点速查（前缀 /micro-form，18 个）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /form/info/page · /form/info/detail | 表单分页/详情 |
| POST | /form/info/create · /form/info/update · /form/info/remove | 创建（自动 v1 草稿）/改名启停/删除 |
| GET | /form/version/page · /form/version/info | 版本分页/详情（含字段集） |
| POST | /form/version/create · /form/version/publish · /form/version/remove | 开新草稿/发布/删除版本 |
| GET | /form/field/list · POST /form/field/save | 字段集查询/整版保存 |
| GET | /form/data/page · /form/data/info · POST /form/data/remove | 数据分页/详情/逻辑删除 |
| GET | /common/form/page · /common/form/detail | 客户端表单分页/渲染定义 |
| POST | /common/form/data/submit | 客户端数据提交 |

## 5. 关键机制

### 5.1 版本状态机（DRAFT / PUBLISHED / ARCHIVED）

- 发布前置：字段数 ≥1 且 field_code 唯一；CAS 条件更新仅 DRAFT→PUBLISHED（0 行即并发流转被拒）
- 发布后：旧 PUBLISHED→ARCHIVED、主表 current_version 更新、formCache.clearCache() 广播
- 同一表单同时仅一个 DRAFT；仅 DRAFT 可删；有数据实例的版本禁删

### 5.2 字段集整版保存

- 仅 DRAFT 可写（PUBLISHED/ARCHIVED 拒绝）；事务内先删后批插全量替换（含 sort）
- field_code 组内唯一；DRAFT 保存不影响发布缓存

### 5.3 提交校验（FieldValidator，fail-fast）

- 顺序：逐字段（必填 → 类型 → props → 选项合法性）→ schema 外未知字段拒绝
- 类型：INPUT/TEXTAREA=字符串、NUMBER=数字、DATE=yyyy-MM-dd、DATETIME=yyyy-MM-dd HH:mm:ss（允许秒省略）、SWITCH=布尔或 0/1、SELECT/RADIO=单值、CHECKBOX=数组
- props_json：maxLength/pattern（字符串）、min/max（NUMBER）、options=[{value,label}]（静态值域）
- 仅 dict_type 无静态 options 不校验值域（字典数据级关联 micro-dict）

### 5.4 FormCache 缓存热更新

- form_code → 当前 PUBLISHED 版本+字段集（仅 ENABLED 且已发布表单；未命中即不存在/停用/未发布）
- Redis key `sh:micro:form:cache:time` 存时间戳 + 本地 Map；12s 轮询（initialDelay 32s）+ 5s 防抖
- clearCache()：本实例立即生效，其他实例 ≤12s 生效

## 6. 依赖

| 依赖 | 说明 |
|------|------|
| sh-redis | StringRedisTemplate（缓存时间戳） |
| sh-mybatis / sh-web | 父 pom 公共依赖（BaseService、PageQuery、R、RemoveReq） |
| micro-dict | form_field.dict_type 数据级关联，无代码依赖 |

管理端前端：`D:\code\sh-demo-ui\sh-form-ui`（appCode=form，表单管理/设计器/版本管理/数据实例四页面）。

## 7. 注意事项与常见问题

| 问题 | 解决 |
|------|------|
| 客户端 detail/submit 报"表单不存在、已停用或无已发布版本" | FormCache 未命中：确认表单 ENABLED 且有 PUBLISHED 版本，等待缓存初始化 |
| 发布后其他实例未生效 | clearCache 已广播时 ≤12s 生效；确认 Redis 可用、时间戳未超 1 分钟过期窗口 |
| 提交报"未知字段 xxx" | data 含 schema 外 fieldCode，客户端字段集需与发布版本一致 |
| 提交报"【label】不能为空/不在选项内" | required/options 校验，检查字段配置 props_json 与 required |
| 已发布版本字段保存被拒 | 设计约束：需显式开新草稿后编辑 |
| 宿主接入 | 仅对接客户端 3 端点；管理端页面由 sh-form-ui 承接 |

---

**最后更新时间**: 2026-12-30
