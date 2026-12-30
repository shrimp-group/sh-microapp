---
name: "micro-validate"
description: "接口参数校验模块。ValidateAop 按 method+uri 拦截宿主接口参数、JSONPath 取值、25 种内置验证器、ValidateRuleCache 热更新缓存。修改 micro-validate 包下代码或配置接口校验规则时触发。"
---

# Micro-Validate 模块

## 1. 适用场景

当用户需要以下操作时触发此 Skill：

- 校验规则管理（ValidateRule）：绑定 API method+uri 的规则 CRUD
- 校验项与验证器配置（ValidateRuleField / ValidateRuleFieldValidator）：fieldCode（JSONPath）+ 验证器类型 + 参数批量保存
- 验证器模板管理（ValidateRuleValidatorTemplate）：复用正则/JS 校验逻辑
- 新增自定义验证器（实现 IValidator + 注册 ValidatorFactory）
- 修改 `com.wkclz.micro.validate` 包下任何代码
- 排查 AOP 校验不生效、缓存不一致等问题

> 本模块 2026-12-30 自 micro-form 规则域迁出（FormRuleAop→ValidateAop、FormRuleCache→ValidateRuleCache、mdm_form_rule* 四级表→validate_*）；表单引擎本身见 `micro-form/SKILL.md`。

## 2. 架构概览

```
ValidateRuleRest / ValidateRuleValidatorRest / ValidateRuleValidatorTemplateRest   （管理端 12 端点）
CommonRuleRest                                                                     （客户端 1 端点）
    ↓
ValidateRuleService / ValidateRuleFieldService / ValidateRuleFieldValidatorService / ValidateRuleValidatorTemplateService
    ↓
ValidateRuleCache（method:uri → 规则+校验项+验证器，sh:micro:validateRule:cache:time）
    ↓
ValidateAop（@Order(Integer.MIN_VALUE)）→ JSONPath 取值 → ValidatorFactory → IValidator 验证器链（fail-fast）
    ↓
validate_rule / validate_rule_field / validate_rule_field_validator / validate_validator_template（4 张表）
```

## 3. AOP 拦截流程

```
HTTP 请求 → ValidateAop(@Around, 最先执行)
  → method+uri 匹配 ValidateRuleCache
      无规则/无校验项 → point.proceed() 直接放行
      有规则 → 第一个业务参数 JSON 序列化（排除 HttpServletRequest/HttpServletResponse/MultipartFile）
             → 逐校验项 JSONPath.eval 取值（fieldCode 不以 $ 开头自动补 $.）
             → 逐验证器 IValidator.validate(value, dto)
                  失败 → R.error(错误信息)，不进入 Controller
                  全部通过 → point.proceed()
```

三个关键限制：**仅校验第一个参数**、**fieldCode 自动补 `$.` 前缀**、**fail-fast 返回首个错误**。

## 4. 验证器速查（25 种，ValidatorTypeEnum / ValidatorFactory / impl 一一对应）

| 分类 | 类型 |
|------|------|
| 必填 | REQUIRED |
| 整数比较 | INTEGER_GT / GE / LT / LE |
| 浮点数比较 | FLOAT_GT / GE / LT / LE |
| 字符串长度比较 | STRING_GT / GE / LT / LE |
| 日期时间 | DATE（yyyy-MM-dd）/ DATETIME / TIME |
| 格式校验 | EMAIL / MOBILE / URL / DOMAIN / IP / ID_CARD |
| 结构 | JSON |
| 自定义 | DIY（正则 + JS 函数，经 JsUtil 执行，返回 "true" 通过） |
| 模板 | TEMPLATE（正则，可复用模板库） |

- 比较值/长度限制由 validatorPattern 承载；msgTemplate 为自定义错误消息
- 模板回填：缓存 SQL `IFNULL(模板表值, 配置表值)`，模板表值优先

## 5. 端点速查（前缀 /micro-validate，13 个）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /rule/page · /rule/info | 规则分页/详情 |
| POST | /rule/create · /rule/update · /rule/remove | 规则 CRUD（均触发 clearCache；remove 级联删校验项与验证器配置） |
| GET | /rule/field_and_validator | 按规则编码查询字段及验证器 |
| POST | /rule/field_and_validator/save | 批量保存字段及验证器 |
| GET | /rule/validator/template/page · /rule/validator/template/info | 模板分页/详情 |
| POST | /rule/validator/template/create · /update · /remove | 模板 CRUD |
| GET | /common/rule | 按 apiMethod+apiUri 查询验证规则清单 |

## 6. 数据模型（4 张表，DDL 见 `resources/sql/micro-validate-ddl.sql`）

| 表 | 关键列 | 说明 |
|----|--------|------|
| validate_rule | api_method + api_uri（UK 含 deleted）、form_rule_code | 主表，method+uri 唯一定位一条规则 |
| validate_rule_field | form_rule_code、field_code（JSONPath）、field_name | 校验项 |
| validate_rule_field_validator | form_rule_code、field_code、validator_type、validator_pattern/function、template_code、msg_template | 验证器配置 |
| validate_validator_template | template_code、validator_pattern/function | 验证器模板库 |

## 7. 缓存（ValidateRuleCache）

- key `method:uri` → ValidateRuleDto（含校验项与验证器链，模板回填在 SQL 内完成）
- Redis key `sh:micro:validateRule:cache:time` 存时间戳 + 本地 Map；12s 轮询（initialDelay 32s）+ 5s 防抖
- clearCache()：本实例立即生效，其他实例 ≤12s 生效；当前仅规则 create/update/remove 触发

## 8. 依赖

| 依赖 | 说明 |
|------|------|
| spring-boot-starter-aop | ValidateAop 环绕通知 |
| sh-redis | StringRedisTemplate（缓存时间戳）、RedisIdGenerator（formRuleCode 生成） |
| sh-mybatis / sh-web | 父 pom 公共依赖（BaseService、PageQuery、R、RemoveReq） |
| fastjson2 / tools.jackson | 经框架依赖传递引入（JSONPath 取值 / 参数序列化） |

## 9. 注意事项与常见问题

| 问题 | 解决 |
|------|------|
| AOP 校验不生效 | 确认 validate_rule 的 api_method+api_uri 与实际请求一致、规则有校验项；确认 ValidateAutoConfig 被扫描 |
| 多参数接口字段未被校验 | AOP 仅校验第一个业务参数，待校验字段需置于首参 |
| JSONPath 取值为 null | fieldCode 路径与请求体 JSON 结构不匹配；非 `$` 开头会自动补 `$.` |
| 修改验证器/校验项后未生效 | `/rule/field_and_validator/save` 与模板 CRUD 当前不触发 clearCache，需等下一次规则 CRUD 广播或重启实例 |
| 自定义验证器不生效 | ValidatorTypeEnum 加枚举 + 实现 IValidator + ValidatorFactory 注册 |
| DIY JS 执行失败 | validatorFunction 语法错误；返回 "true" 为通过，空返回回退 msgTemplate |
| 请求无参数报错 | 返回"参数校验: 未检测到任何参数"，属预期 fail-fast 行为 |

---

**最后更新时间**: 2026-12-30
