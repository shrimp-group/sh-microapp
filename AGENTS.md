# sh-microapp 项目开发指南

本文档帮助开发者快速理解 `sh-microapp` 项目的整体架构、模块职责和开发规范。

## 📦 项目概述

`sh-microapp` 是微应用集合项目，每个模块承接相对独立的业务能力，被主应用依赖后使用。基于 Spring Boot 4.x + Java 25 构建，统一依赖 sh-framework 框架。

| 属性 | 值 |
|------|------|
| GroupId | `com.wkclz.microapp` |
| 版本 | `5.0.1-SNAPSHOT` |
| 父 POM | `com.wkclz.framework:sh-parent:5.0.1-SNAPSHOT` |
| Java | 25 |
| Spring Boot | 4.0.6 |
| ORM | MyBatis 4.0.1 + PageHelper |
| 缓存 | Redis (Lettuce) |

---

## 🏗️ 架构设计

```
┌─────────────────────────────────────────────────────────────┐
│                      主应用 (业务系统)                        │
│              引入所需 micro-* 模块依赖                         │
└─────────────────────────────────────────────────────────────┘
                              ↓ 依赖
┌─────────────────────────────────────────────────────────────┐
│                    sh-microapp (微应用集合)                    │
│                                                              │
│  micro-dict    micro-fileos  micro-form    micro-msg         │
│  micro-audit   micro-pdf     micro-mask    micro-pay         │
│  micro-seq     micro-fun     micro-k8s     micro-liteflow    │
│  micro-rmcheck micro-material micro-wxmp   micro-validate    │
│  micro-autotest micro-report  micro-dag    micro-dbview      │
│  micro-points  micro-flowable                                 │
└─────────────────────────────────────────────────────────────┘
                              ↓ 依赖
┌─────────────────────────────────────────────────────────────┐
│                    sh-framework (基础框架)                     │
│                                                              │
│  sh-bom    sh-core    sh-tool    sh-mybatis    sh-web        │
│  sh-redis  sh-spring  sh-mqtt    sh-xxljob                   │
└─────────────────────────────────────────────────────────────┘
```

---

## 📁 模块清单

### 数据管理类

| 模块 | 说明 | API 前缀 | 核心能力 |
|------|------|----------|----------|
| `micro-dict` | 数据字典 | `/micro-dict` | 字典类型/字典项 CRUD、跨环境 Copy/Paste、Redis Pub/Sub 缓存 |
| `micro-seq` | 序列号生成 | `/micro-seq` | 按 dictType 生成业务序列号 |
| `micro-material` | 物料管理 | `/micro-material` | 物料/物料组/物料版本/物料关联 CRUD、物料选择器 |
| `micro-form` | 动态表单引擎 | `/micro-form` | 动态表单引擎：表单定义+版本管理+字段设计+数据实例全托管、JSON 宽表、提交校验（fail-fast）、FormCache 缓存热更新；管理端 15 端点+客户端 3 端点，接口参数校验域已拆分至 micro-validate |

### 文件与文档类

| 模块 | 说明 | API 前缀 | 核心能力 |
|------|------|----------|----------|
| `micro-fileos` | 文件管理 | `/micro-fileos` | 多 OSS 提供商(阿里云/S3/MinIO)、签名链接、Magic Bytes 校验 |
| `micro-pdf` | PDF 生成 | `/micro-pdf` | PDF 模板管理、基于模板生成 PDF |

### 消息与通知类

| 模块 | 说明 | API 前缀 | 核心能力 |
|------|------|----------|----------|
| `micro-msg` | 消息通知 | `/micro-msg` | 消息模板/通知/用户记录/用户设置管理 |
| `micro-mask` | 数据脱敏 | `/micro-mask` | 脱敏规则管理、响应自动脱敏(ResponseAdvice) |

### 审计与校验类

| 模块 | 说明 | API 前缀 | 核心能力 |
|------|------|----------|----------|
| `micro-audit` | 变更审计 | `/micro-audit` | 数据变更日志记录、字段差异对比 |
| `micro-rmcheck` | 合规校验 | `/micro-rmcheck` | 校验规则/规则项管理、合规检查 API |
| `micro-validate` | 接口参数校验 | `/micro-validate` | 校验规则/校验项/验证器模板管理、ValidateAop 按 method+uri 拦截宿主接口参数（JSONPath 取值、仅校验第一个参数）、25 种内置验证器、Redis 时间戳热更新缓存（自 micro-form 规则域迁出） |

### 支付类

| 模块 | 说明 | API 前缀 | 核心能力 |
|------|------|----------|----------|
| `micro-pay` | 支付集成 | `/micro-pay` | 微信支付/支付宝配置与订单管理、PayOrderSpi（支付-订单交互 SPI，供订单模块实现，提供订单信息查询与状态更新）、积分支付集成（下单时积分消费 consume、支付失败补偿 releaseConsume）、退款编排（总单/子单两个退款入口，总单退款经 releaseConsume 释放冻结与回退已扣积分，子单退款通过 SPI 获取子单 points 并调 pointsRefundService.refund 退还；退款积分是否退还受 `pay.points-refund-on-refund.enable` 开关控制，默认启用） |

### 积分类

| 模块 | 说明 | API 前缀 | 核心能力 |
|------|------|----------|----------|
| `micro-points` | 积分账户 | `/micro-points` | 积分钱包/发放/试算/消费(冻结→异步扣减)/回退/过期/对账 |

### 微信类

| 模块 | 说明 | API 前缀 | 核心能力 |
|------|------|----------|----------|
| `micro-wxmp` | 微信公众号 | `/micro-wxmp` | 公众号消息处理/事件处理/客服消息/用户管理 |

### 基础设施类

| 模块 | 说明 | API 前缀 | 核心能力 |
|------|------|----------|----------|
| `micro-liteflow` | 规则引擎 | `/micro-liteflow` | LiteFlow 链/脚本管理、规则编排 |
| `micro-fun` | 函数管理 | `/micro-fun` | 函数分类/函数定义、JS 脚本引擎执行 |
| `micro-k8s` | K8s 管理 | `/micro-k8s` | Kubernetes 集群配置/资源查询/自定义 API、Pod 滚动日志(SSE) |
| `micro-autotest` | 自动化测试 | `/micro-autotest` | REST 接口扫描/自动 Mock/测试执行/报告生成(MD+HTML) |
| `micro-dbview` | 数据库管理 | `/micro-dbview` | 元数据查询/SQL 分级权限执行/DDL 操作/表结构对比同步（schemadiff），数据源来源于 micro-ds 经 DsApi 按 ds_code 路由 |
| `micro-report` | 报表管理 | `/micro-report` | SQL 报表定义/参数与结果字段管理/动态查询执行/Excel 导出 |
| `micro-flowable` | 流程引擎 | `/micro-flowable` | 对接 sh-flowable-server（依赖 sh-flowable-client SDK），封装流程定义/流程实例/任务/历史等能力；抄送体系（CC 节点动作后置检测生成抄送、我的抄送分页/已读） |
| `micro-dag` | 业务编排 | `/micro-dag` | DAG 定义/发布、分布式对等调度、失败重试、人工干预治理、节点分类（SYSTEM/DEMO/BUSINESS）、系统节点 handler 化（开始/结束/分支/定时器，定时器支持延时与 cron）、开始节点时间驱动（cron 事件驱动精确调度 + 发布刷新广播 + 低频兜底校对）、发起后即时唤醒调度、handler 显式失败语义（NodeResult.fail）、过程日志上报（NODE_LOG/log_text）、图形编排设计器（sh-dag-ui） |
| `micro-shorturl` | 短网址 | `/micro-shorturl` | 短链生成/公开跳转(/d/*)/访问统计(PV/UV)/管理端 |
| `micro-ds` | 动态数据源（client 运行时 + manager 维护） | `/micro-ds` | `DsApi.use` 按编码路由、懒建池/空闲回收、只读强制；数据源维护 REST/管理页 |
| `micro-config` | 配置中心 | `/micro-config` | 配置项维护（key/value/type/desc/nullable/验证正则/SpEL 验证函数）、变更历史（旧值/新值）、client 运行时 ConfigApi、@Value 动态刷新（模拟 Apollo：变更信号事件 + client 自查 DB 重拉 + 轮询兜底） |

---

## 🔧 模块开发规范

### 标准目录结构

每个 micro-* 模块遵循统一的目录结构：

```
micro-xxx/
├── pom.xml
├── README.md                          # 可选
├── AGENTS.md                          # 模块开发指南
└── src/main/
    ├── java/com/wkclz/micro/xxx/
    │   ├── XxxAutoConfig.java         # 自动配置（@ComponentScan + @MapperScan）
    │   ├── api/                       # 对外 API 接口（供其他模块调用）
    │   ├── bean/
    │   │   ├── entity/                # 数据库实体（extends BaseEntity）
    │   │   ├── dto/                   # 数据传输对象
    │   │   └── enums/                 # 枚举
    │   ├── cache/                     # 缓存（Redis Pub/Sub）
    │   ├── config/                    # 配置类
    │   ├── mapper/            # MyBatis Mapper 接口
    │   ├── helper/                    # 辅助工具类
    │   ├── rest/                      # REST 控制器
    │   │   ├── Route.java             # 路由常量（@Router 注解）
    │   │   └── *Rest.java             # REST 控制器
    │   ├── service/                   # 业务服务（extends BaseService）
    │   └── utils/                     # 工具类
    └── resources/
        ├── META-INF/spring/
        │   └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
        └── mapper/                    # MyBatis XML 映射文件
```

### 自动配置类命名

```java
@Configuration
@ComponentScan(basePackages = {"com.wkclz.micro.xxx"})
@MapperScan(basePackages = {"com.wkclz.micro.xxx.mapper"})
public class XxxAutoConfig {
}
```

注册文件 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`：
```
com.wkclz.micro.xxx.XxxAutoConfig
```

### Route 路由常量

```java
@Router(module = "micro-xxx", prefix = Route.PREFIX)
public interface Route {
    String PREFIX = "/micro-xxx";

    String PAGE = "/page";
    // ...
}
```

### 实体定义

```java
@Data
@EqualsAndHashCode(callSuper = true)
public class MdmXxx extends BaseEntity {
    private String xxxCode;
    private String xxxName;
}
```

> 命名前缀约定：新模块不再强制 `Mdm` 前缀，可按业务域自由命名（如 `DagInstance`、`PayOrder`）；存量模块两种风格（Mdm 前缀派与无前缀派）共存，不再批量重命名。
>
> 拷贝方法约定：实体类（bean/entity）与 Dto 类（bean/dto）的 copy/copyIfNotNull 方法**一律保留**——实体拷贝统一使用实体自带（或 `BaseEntity` 内置）的静态方法 `copy(source, target)`（全量）/`copyIfNotNull(source, target)`（增量），禁止替换为 `BeanUtil`；Dto 的 copy 为 `BeanUtil` 胶水示例代码，即使暂无调用方也保留，已有调用方保持 `Dto.copy(...)` / `Dto::copy` 静态调用形态；`BeanUtil.cp(source, Target.class)` 仅用于 Req→Entity、Entity→Resp 等无手写拷贝方法的转换。

### Mapper 定义

```java
@Mapper
public interface MdmXxxMapper extends BaseMapper<MdmXxx> {
    // 自定义方法在 XML 中实现
}
```

### Service 定义

```java
@Service
public class MdmXxxService extends BaseService<MdmXxx, MdmXxxMapper> {
    // 继承通用 CRUD: insert, insertBatch, deleteById, updateById,
    // selectById, selectAll, selectByEntity, selectPage 等
}
```

### REST 控制器

```java
@RestController
@RequestMapping(Route.PREFIX)
public class XxxRest {

    @Autowired
    private MdmXxxService service;

    @GetMapping(Route.PAGE)
    public R<PageData<MdmXxx>> page(MdmXxx entity) {
        PageData<MdmXxx> page = service.selectPage(entity);
        return R.ok(page);
    }
}
```

---

## 🔗 依赖关系

### 框架依赖

| 框架模块 | 说明 | 典型使用 |
|----------|------|----------|
| `sh-bom` | BOM 版本管理 | 统一第三方依赖版本 |
| `sh-core` | 核心基础 | BaseEntity、R、CommonException、UserContext |
| `sh-tool` | 工具集 | 加密、字符串、日期、Bean 操作 |
| `sh-mybatis` | ORM | BaseMapper(14 方法)、BaseService、PageQuery |
| `sh-web` | Web 扩展 | ErrorHandler、RestHelper、IpHelper |
| `sh-redis` | Redis | RedisHelper、RedisLock、RedisMessageQueue |
| `sh-spring` | Spring 扩展 | SpringContextHolder、SnowflakeHelper、MailUtil |
| `sh-mqtt` | MQTT | @MqttController、MqttProducer |
| `sh-xxljob` | 定时任务 | @XxlJob 注解开发 |

### 模块间依赖

```
micro-dict ← micro-form/micro-mask/micro-seq (字典选项/脱敏字典/序列号类型，数据层引用，无代码依赖)
micro-fileos ← micro-wxmp (FileosSignApi 签名头像)、micro-material (FileosDeleteApi/FileosSignApi)
micro-points ← micro-pay (积分支付/退款积分回退)
micro-ds-client ← micro-ds-manager (维护端依赖运行时，数据源变更后 refresh 活跃池)、micro-dbview (目标库操作经 DsApi 按 ds_code 路由，dbview 不再自持数据源维护)
micro-config-client ← micro-config-manager (维护端依赖运行时，变更后 afterCommit 仅发布信号事件，client 自查 DB 重拉快照并刷新 @Value)
sh-flowable-client ← micro-flowable (流程引擎对接，外部工程 com.wkclz.flowable:sh-flowable-client:1.0.0-SNAPSHOT)
```

---

## 🛠️ 开发流程

### 新建模块

1. 创建 `micro-xxx` 目录，编写 `pom.xml`（parent 指向 sh-microapp）
2. 创建 `XxxAutoConfig.java` 自动配置类
3. 创建 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
4. 在父 `pom.xml` 的 `<modules>` 中添加 `<module>micro-xxx</module>`
5. 按标准目录结构创建 entity / mapper / service / rest
6. 创建 `Route.java` 定义路由常量
7. 编写 `AGENTS.md` 模块开发指南
8. 在 `.trae/skills/micro-apps/<module>/SKILL.md` 创建模块级技能文档（集中存放于根 `.trae/skills/micro-apps/`，父级索引见 `.trae/skills/micro-apps/SKILL.md`）

### 引用模块

```xml
<dependency>
    <groupId>com.wkclz.microapp</groupId>
    <artifactId>micro-xxx</artifactId>
</dependency>
```

---

## 📊 数据库规范

### 命名

- 表名：蛇形命名法，如 `mdm_dict`、`mdm_dict_item`
- 字段名：蛇形命名法，Java 实体自动转驼峰
- 主键：`id` (bigint AUTO_INCREMENT)
- 编码字段：`xxx_code` (唯一索引)

### 基础字段（DbColumnEntity）

| 数据库字段 | Java 字段 | 类型 | 说明 |
|-----------|----------|------|------|
| `id` | `id` | bigint | 主键 |
| `sort` | `sort` | int | 排序 |
| `create_time` | `createTime` | datetime | 创建时间 |
| `create_by` | `createBy` | varchar(31) | 创建人 |
| `update_time` | `updateTime` | datetime | 修改时间 |
| `update_by` | `updateBy` | varchar(31) | 修改人 |
| `remark` | `remark` | varchar(255) | 备注 |
| `version` | `version` | int | 乐观锁 |
| `deleted` | — | varchar(24) | 逻辑删除(0=未删除) |

### 扩展字段（BaseEntity）

| 数据库字段 | Java 字段 | 说明 |
|-----------|----------|------|
| `xxx_code` | `xxxCode` | 业务编码 |
| `tenant_code` | `tenantCode` | 租户编码 |

---

## ⚠️ 注意事项

1. **版本统一管理**：所有第三方依赖版本由 `sh-bom` 管理，子模块 pom.xml 不指定版本号
2. **逻辑删除**：所有表使用 `deleted` 字段，删除时写入时间戳，BaseMapper 自动过滤
3. **乐观锁**：更新时必须传 `version`，BaseMapper 自动 `AND version=#{version}`
4. **自动填充**：`MyBatisUpdateInterceptor` 自动填充 `createBy`/`updateBy`，清空时间字段由数据库默认值填充
5. **缓存一致性**：使用 Redis Pub/Sub 广播缓存刷新，3 秒防抖
6. **异常处理**：统一使用 `ValidationException.of("消息")` 或其他 CommonException 子类
7. **响应封装**：所有 REST 接口返回 `R<T>` 统一响应对象
8. **事务注解**：`@Transactional` 放在 Service 层

---

## 🆘 常见问题

| 问题 | 解决 |
|------|------|
| 模块未被 Spring 扫描到 | 检查 AutoConfiguration.imports 文件和 @ComponentScan 包路径 |
| Mapper 无法注入 | 检查 @MapperScan 包路径是否包含 Mapper 接口所在包 |
| 依赖版本冲突 | 检查 sh-bom 是否统一管理，不要在子模块指定版本号 |
| 缓存不一致 | 确认 Redis Pub/Sub 频道正常通信 |
| 乐观锁更新失败 | 前端必须回传 version 字段 |

---

## 编码规则

> 以下规则为 harness 工程强制规范，AI 编码时必须遵循：

1. **禁止调用系统资源**：仅能使用当前目录下的代码资源，不得调用系统级命令或外部系统资源
2. **保留已有注释**：不要移除已添加的注释，除非相关代码块已变动
3. **关键位置加日志**：实现业务逻辑时，在关键位置添加 log 日志打印（方法入口、分支判断、异常捕获、外部调用）
4. **更新文档**：任务完成后，必须更新本文件（AGENTS.md）以及相关的故事文件
5. **Req/Resp 封装**：所有请求参数封装 Req 对象（除非参数只有一个值），所有返回内容封装 Resp 对象（除非返回只有一个值）

## 质量门禁
- lint: `mvn checkstyle:check`（规则见 [config/checkstyle.xml](config/checkstyle.xml)，已绑定 validate 阶段自动执行）
- test: `mvn test`
- build: `mvn package -DskipTests`
- typecheck: `mvn compile`
- coverage: `mvn verify`——jacoco:check 强制各模块 **LINE 覆盖率 100%**（漏测代码构建失败），报告见各模块 `target/site/jacoco/index.html`；排除 `*AutoConfig`、`Route`、`testsupport`，Lombok 生成方法经根目录 lombok.config 过滤；测试基建见 [micro-test-support](micro-test-support/)

## 代码规范
公共规范统一保留在 harness 工程，本仓库不再复制，按路径引用：
- 参照： sh-harness

## 研发规范
- 参照： sh-harness


## Stories
见 [docs/stories/](docs/stories/) 目录，按业务域分组

## 项目上下文
见 [CONTEXT.md](CONTEXT.md)
