# micro-validate 模块开发指南

## 模块概述

micro-validate 是 sh-microapp 微应用集合中的接口参数校验模块：管理端维护校验规则（绑定 API method+uri）→ 校验项（JSONPath）→ 验证器配置三级结构，运行时由 ValidateAop 对宿主全部 Controller 接口自动拦截校验，无需业务代码硬编码。模块于 2026-12-30 自 micro-form 规则域整体迁出独立（FormRuleAop→ValidateAop、FormRuleCache→ValidateRuleCache、mdm_form_rule* 四级表→validate_* 四张表，实体去 Mdm 前缀，API 前缀 `/micro-form/form/rule*`→`/micro-validate/rule*`）。

- **GroupId**: `com.wkclz.microapp`
- **ArtifactId**: `micro-validate`
- **API 前缀**: `/micro-validate`

## 架构设计

```
ValidateRuleRest / ValidateRuleValidatorRest / ValidateRuleValidatorTemplateRest   （管理端 12 端点）
CommonRuleRest                                                                     （客户端 1 端点）
    ↓
ValidateRuleService / ValidateRuleFieldService / ValidateRuleFieldValidatorService / ValidateRuleValidatorTemplateService
    ↓
ValidateRuleCache（method:uri → 规则+校验项+验证器，Redis 时间戳 sh:micro:validateRule:cache:time + 本地 Map，12s 轮询 + 5s 防抖）
    ↓
ValidateAop（@Order(Integer.MIN_VALUE)，切点 @within Controller/RestController，排除 org.springframework 包）
    → method+uri 匹配规则 → JSONPath 提取第一个参数字段值 → ValidatorFactory → IValidator 验证器链（fail-fast）
    ↓
ValidateRuleMapper / ValidateRuleFieldMapper / ValidateRuleFieldValidatorMapper / ValidateRuleValidatorTemplateMapper
（validate_rule / validate_rule_field / validate_rule_field_validator / validate_validator_template）
```

## 目录结构

```
src/main/java/com/wkclz/micro/validate/
├── ValidateAutoConfig.java                # 自动配置（@ComponentScan + @MapperScan）
├── aop/
│   └── ValidateAop.java                   # 环绕通知切面（@Order(Integer.MIN_VALUE)）
├── bean/
│   ├── dto/                               # ValidateRuleDto / ValidateRuleFieldDto / ValidateRuleFieldValidatorDto / ValidateRuleValidatorTemplateDto
│   ├── entity/                            # ValidateRule / ValidateRuleField / ValidateRuleFieldValidator / ValidateRuleValidatorTemplate
│   ├── enums/
│   │   └── ValidatorTypeEnum.java         # 25 种验证器类型
│   ├── req/                               # ValidateRule*Req + CommonRuleReq
│   └── resp/                              # ValidateRule*Resp + CommonRuleResp
├── cache/
│   └── ValidateRuleCache.java             # 校验规则缓存（sh:micro:validateRule:cache:time）
├── mapper/                                # 4 个 Mapper
├── rest/
│   ├── Route.java                         # 路由常量（@Router 注解）
│   ├── ValidateRuleRest.java              # 校验规则管理
│   ├── ValidateRuleValidatorRest.java     # 校验项字段及验证器
│   ├── ValidateRuleValidatorTemplateRest.java  # 验证器模板管理
│   └── CommonRuleRest.java                # 客户端规则清单查询
├── service/                               # 4 个 Service
└── validator/
    ├── IValidator.java                    # 验证器接口（null=通过）
    ├── ValidatorFactory.java              # 验证器工厂（静态注册 + registerValidator 动态注册）
    └── impl/                              # 25 个验证器实现

resources：META-INF/spring/...AutoConfiguration.imports、mapper/*.xml、sql/micro-validate-ddl.sql
```

## API 端点清单（前缀 `/micro-validate`，共 13 个：管理端 12 + 客户端 1）

| 分组 | 方法 | 路径 | 说明 |
|------|------|------|------|
| 校验规则 | GET | `/rule/page` | 规则分页 |
| 校验规则 | GET | `/rule/info` | 规则详情 |
| 校验规则 | POST | `/rule/create` | 创建规则（formRuleCode 缺省时自动生成 `form_rule_` 前缀），广播缓存刷新 |
| 校验规则 | POST | `/rule/update` | 修改规则，广播缓存刷新 |
| 校验规则 | POST | `/rule/remove` | 删除规则（级联删除校验项与验证器配置），广播缓存刷新 |
| 校验项配置 | GET | `/rule/field_and_validator` | 按规则编码查询字段及验证器列表 |
| 校验项配置 | POST | `/rule/field_and_validator/save` | 批量保存字段及验证器 |
| 验证器模板 | GET | `/rule/validator/template/page` | 模板分页 |
| 验证器模板 | GET | `/rule/validator/template/info` | 模板详情 |
| 验证器模板 | POST | `/rule/validator/template/create` | 模板创建 |
| 验证器模板 | POST | `/rule/validator/template/update` | 模板修改 |
| 验证器模板 | POST | `/rule/validator/template/remove` | 模板删除 |
| 客户端 | GET | `/common/rule` | 按 apiMethod + apiUri 查询验证规则清单 |

## 核心机制

### ValidateAop 拦截流程

- 切点：`@within(Controller) || @within(RestController)`，排除 `org.springframework..*`；`@Order(Integer.MIN_VALUE)` 最先执行
- 按 HTTP method + requestURI 匹配 ValidateRuleCache（无规则或规则无校验项直接放行）
- 取方法第一个参数（排除 HttpServletRequest/HttpServletResponse/MultipartFile 后）JSON 序列化为校验对象
- 逐校验项 JSONPath 取值（fieldCode 不以 `$` 开头自动补 `$.`），逐验证器执行，任一失败即返回 `R.error(错误信息)` 不进入 Controller，全部通过放行

### 验证器体系（25 种）

- `IValidator.validate(value, validatorDto)` 返回 null 即通过，否则返回错误信息
- 类型清单（ValidatorTypeEnum / ValidatorFactory / impl 三处一一对应）：REQUIRED；INTEGER_GT/GE/LT/LE；FLOAT_GT/GE/LT/LE；STRING_GT/GE/LT/LE（比较值或长度限制由 validatorPattern 承载）；DATE/DATETIME/TIME；EMAIL/MOBILE/URL/DOMAIN/IP/ID_CARD；JSON；DIY；TEMPLATE
- DiyValidator：validatorPattern 正则先行（不匹配返回 msgTemplate）；validatorFunction 为 JS 函数源码，经 JsUtil.exec 执行（入参为解析后的 JSONObject），返回 `"true"` 通过，空返回回退 msgTemplate，再回退 `fieldName + " 验证失败"`
- TemplateValidator / 模板回填：配置表自身 validator_pattern/validator_function 优先级低于模板表回填（缓存 SQL `IFNULL(模板值, 配置值)`，模板表值在前）
- 新增验证器：ValidatorTypeEnum 加枚举值 → 实现 IValidator → ValidatorFactory 静态块注册（或 registerValidator 动态注册）

### ValidateRuleCache（缓存热更新）

- 缓存 key `method:uri` → ValidateRuleDto（含校验项与验证器链，模板回填在 SQL 内完成）
- Redis key（`sh:micro:validateRule:cache:time`）存刷新时间戳，本地静态 Map 存数据；`@Scheduled(fixedDelay=12s, initialDelay=32s)` 轮询比对，init() 内置 5 秒防抖
- clearCache() 写 Redis 时间戳（1 分钟过期）→ 本实例立即生效，其他实例 12 秒内轮询生效

## 数据库表（resources/sql/micro-validate-ddl.sql）

| 表名 | 实体 | 关键列 | 说明 |
|------|------|--------|------|
| `validate_rule` | ValidateRule | form_rule_code、form_rule_name、api_method、api_uri（UK：api_method+api_uri+deleted） | 校验规则主表，api_method+api_uri 唯一定位一条规则 |
| `validate_rule_field` | ValidateRuleField | form_rule_code、field_code（JSONPath 表达式）、field_name | 校验项 |
| `validate_rule_field_validator` | ValidateRuleFieldValidator | form_rule_code、field_code、validator_type、validator_pattern、validator_function、template_code、msg_template | 校验项验证器配置 |
| `validate_validator_template` | ValidateRuleValidatorTemplate | template_code、template_name、validator_pattern、validator_function | 验证器模板库 |

均含 BaseEntity 标准字段（tenant_code/sort/审计字段/version/deleted）。旧表 mdm_form_rule / mdm_form_rule_field / mdm_form_rule_field_validator / mdm_form_rule_validator_template 弃用，删表语句以注释附于 DDL 脚本尾部。

## 依赖关系

- **spring-boot-starter-aop**（模块自持）：ValidateAop 环绕通知
- **sh-redis**（模块自持）：StringRedisTemplate（缓存时间戳）、RedisIdGenerator（formRuleCode 生成）
- **sh-mybatis / sh-web**：父 pom 统一公共依赖（BaseEntity、R、BaseService、PageQuery、RemoveReq）
- sh-core / sh-tool 经依赖传递引入（ValidationException、JsUtil、BeanUtil）；fastjson2 JSONPath / tools.jackson ObjectMapper 经框架依赖传递引入

模块间依赖：sh-microapp 内无其他 micro-* 模块引用 `com.wkclz.micro.validate`；与 micro-form 仅存在历史迁移关系，无代码与数据级关联。

## 开发注意事项

1. **仅校验第一个参数**：AOP 暂时只取方法第一个业务参数（排除 Servlet/MultipartFile 类型）做 JSON 序列化校验，多参数接口需将待校验字段置于首参
2. **fieldCode 自动补前缀**：校验项 fieldCode 不以 `$` 开头时自动补 `$.`（JSONPath 根对象取值），无需手工携带
3. **DIY JS 安全**：validatorFunction 为 JS 源码字符串，经 JsUtil 在服务端执行，仅允许受控来源维护（管理端），返回 `"true"` 视为通过
4. **缓存刷新范围**：clearCache 仅由规则 create/update/remove 触发；`/rule/field_and_validator/save` 与验证器模板 create/update/remove 当前未广播缓存刷新，相关变更需等下一次规则变更广播或实例重启后方能生效
5. **Route 常量**：路由统一在 `rest/Route.java` 维护，`@Router(module = "micro-validate", prefix = "/micro-validate")`
6. **异常处理**：Service 层统一 `ValidationException.of("消息")`，AOP 校验失败返回 `R.error(错误信息)`

---

**最后更新时间**: 2026-12-30
