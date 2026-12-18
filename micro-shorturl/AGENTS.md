# micro-shorturl 模块开发指南

## 模块概述

micro-shorturl 是 sh-microapp 微应用集合中的短网址模块，提供短链生成、公开跳转与访问统计。业务方通过 `ShortUrlApi` 将长链接转换为短链接（`/d/{shortCode}`），管理端提供短链管理与 PV/UV 统计。

- **GroupId**: `com.wkclz.microapp`
- **ArtifactId**: `micro-shorturl`
- **API 前缀**: `/micro-shorturl`
- **公开跳转前缀**: `/d`（免鉴权）
- **数据表**: `su_link`（短链主表）、`su_visit_log`（访问明细表）

## 架构设计

```
宿主应用
    ↓ shortUrlApi.create(ShortUrlCreateReq)
API             ShortUrlApi（委托 SuLinkService）
    ↓
Service         SuLinkService（创建复用/冲突升位/目标更新/状态切换/删除）
                RedirectService（正负缓存/回源/失效判断/访问埋点）
                SuVisitLogService（明细分页/按短码统计/按业务分类统计）
    ↓
Mapper          SuLinkMapper / SuVisitLogMapper
REST            SuLinkRest（管理端）/ SuStatRest（统计）/ RedirectRest（公开跳转）
```

跳转链路：

```
用户 → GET /d/{shortCode} → RedirectRest → RedirectService
      （Redis 正缓存 1h / 负缓存 300s → 未命中回源 su_link → 失效判断
        → 命中：写 su_visit_log + su_link.visit_count 累加 → 302 Location: targetUrl）
      未命中/不存在/过期/停用/目标地址编码失败 → 404 + 单一文案 HTML
```

| 机制 | 说明 |
|------|------|
| 短码字符集 | 小写字母 + 数字去易混淆字符（不含 `o`/`l`/`0`/`1`），共 32 字符 |
| 随机短码 | 默认 6 位（可配 6~8），同长度冲突 5 次自动升位至 8 位，8 位仍冲突报错；SecureRandom 生成 |
| 自定义短码 | 6~16 位，冲突直接报错，不自动重试 |
| 大小写不敏感 | 生成统一小写；列 collation `utf8mb4_unicode_ci`，查询与唯一索引天然不区分大小写 |
| 防重复 | 同 `bizType + targetUrl` 存在启用未过期短链则复用；bizType 归一化为空串（空串为无分类），复用判定按 `biz_type` 精确等值 |
| 有效期 | `expireTime` 可选，默认 `2099-12-31 23:59:59`（近似永久） |
| 过期处理 | 跳转时惰性判断，无定时任务 |
| 缓存 | 正缓存 TTL 1h；负缓存（不存在/已失效）TTL 300s 防穿透 |
| 404 单一文案 | "链接不存在或已失效"，不区分不存在/过期/停用/目标地址编码失败，防枚举猜测 |
| 重定向语义 | 302，保证每次访问可统计；Location 经 `UriComponentsBuilder` 编码（含非 ASCII 目标可跳转），构造非法时走 404 |

## 目录结构

```
micro-shorturl/src/main/java/com/wkclz/micro/shorturl/
├── ShorturlAutoConfig.java            # 自动配置（@ComponentScan + @MapperScan）
├── api/
│   └── ShortUrlApi.java               # 对外生成 API（@Component）
├── bean/
│   ├── constant/                      # ShorturlConstants（字符集/长度/缓存 key/TTL/404 页 HTML）
│   ├── dto/                           # CachedLink（缓存对象）/ SuStatSummaryDto
│   ├── entity/                        # SuLink / SuVisitLog
│   ├── enums/                         # SuLinkStatusEnum（1 启用 / 0 停用）/ SuStatGroupByEnum（code/bizType）
│   ├── req/                           # ShortUrlCreateReq / SuLinkPageReq / SuLinkUpdateReq
│   │                                  # SuLinkStatusReq / SuStatSummaryReq / SuVisitLogPageReq
│   └── resp/                          # ShortUrlCreateResp / SuLinkResp / SuStatSummaryResp / SuVisitLogPageResp
├── config/
│   └── ShorturlConfig.java            # micro-shorturl.domain / code-length
├── helper/
│   └── ShortCodeHelper.java           # 规范化 / 格式校验 / 随机短码生成
├── mapper/                            # SuLinkMapper / SuVisitLogMapper
├── rest/
│   ├── Route.java                     # 路由常量（@Router）
│   ├── SuLinkRest.java                # 管理端 REST
│   ├── SuStatRest.java                # 统计 REST
│   └── RedirectRest.java              # GET /d/{shortCode}（公开，免鉴权）
└── service/
    ├── SuLinkService.java             # 短链管理核心 + 单表服务
    ├── RedirectService.java           # 跳转解析核心
    └── SuVisitLogService.java         # 访问明细服务
```

resources：`META-INF/spring/...AutoConfiguration.imports`、`mapper/SuLinkMapper.xml`、`mapper/SuVisitLogMapper.xml`

## API 端点清单

管理端（前缀 `/micro-shorturl`，需鉴权）：

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-shorturl/link/page` | 短链分页（短码精确/关键字模糊/业务分类/状态/过期过滤），记录附带完整短链地址 |
| GET | `/micro-shorturl/link/info` | 短链详情（附带完整短链地址） |
| POST | `/micro-shorturl/link/update` | 修改目标地址与备注（id+version 乐观锁），成功后清缓存 |
| POST | `/micro-shorturl/link/status` | 启用/停用切换，成功后清缓存 |
| POST | `/micro-shorturl/link/remove` | 逻辑删除（id 或 ids），删除后逐个清缓存 |

统计（前缀 `/micro-shorturl`，需鉴权）：

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-shorturl/stat/summary` | PV/UV 聚合，`groupBy=code` 按短码、`groupBy=bizType` 按业务分类；支持 shortCode/bizType/timeFrom/timeTo 过滤 |
| GET | `/micro-shorturl/stat/page` | 访问明细分页（短码/业务分类/时间范围） |

公开跳转（免鉴权）：

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/d/{shortCode}` | 302 重定向到目标地址；未命中返回 404 单一文案 HTML |

## 宿主应用使用方式

```java
@Autowired ShortUrlApi shortUrlApi;

// 最简调用：仅目标地址，有效期默认长期
ShortUrlCreateReq req = new ShortUrlCreateReq();
req.setTargetUrl("https://example.com/activity/2026/landing?page=1");
ShortUrlCreateResp resp = shortUrlApi.create(req);
// resp.getShortUrl()   完整短链（如 https://s.example.com/d/ab3k9x）
// resp.getShortCode()  短码
// resp.getExpireTime() 过期时间

// 指定业务分类（仅统计维度）与过期时间
req.setBizType("marketing");
req.setExpireTime(LocalDateTime.of(2027, 12, 31, 23, 59, 59));

// 自定义短码（6~16 位，冲突直接报错）
req.setCustomCode("spring2027");
```

## 数据库表

建表语句见 [docs/ddl.sql](docs/ddl.sql)。公共字段遵循项目模板（id/sort/create_*/update_*/remark/version/deleted），字符集 utf8mb4 / utf8mb4_unicode_ci，唯一索引含 `deleted`。

### su_link 短链主表

| 字段 | 说明 |
|------|------|
| `short_code` | 短码，唯一索引 `uk_short_code(short_code, deleted)` |
| `target_url` | 目标地址 varchar(2048) |
| `biz_type` | 业务分类（NOT NULL DEFAULT ''，空串为无分类，仅统计维度），索引 `idx_biz_type` |
| `expire_time` | 过期时间，默认 `2099-12-31 23:59:59` |
| `status` | 1 启用 / 0 停用，对应 `SuLinkStatusEnum` |
| `visit_count` | 累计 PV |
| `custom_flag` | 是否自定义短码 |

### su_visit_log 访问明细表

| 字段 | 说明 |
|------|------|
| `short_code` | 短码（业务编码关联，不用 id） |
| `biz_type` | 冗余分类（NOT NULL DEFAULT ''，取自短链缓存），便于按分类聚合 |
| `ip` | 访客 IP（IpHelper），UV 统计口径 |
| `user_agent` / `referer` | UA / 来源页（入库前截断至 512，与列宽一致） |

索引：`idx_code_time(short_code, create_time)`（访问时间复用公共字段 `create_time`）、`idx_biz_type(biz_type)`。

## 配置项

| 配置 | 默认值 | 说明 |
|------|--------|------|
| `micro-shorturl.domain` | 无 | 短链域名如 `https://s.example.com`；未配置回退请求 Host，均无则返回相对路径 `/d/{code}` |
| `micro-shorturl.code-length` | 6 | 随机短码起始长度 6~8，冲突自动升位至 8 |

## 部署要求

1. 执行 [docs/ddl.sql](docs/ddl.sql) 建表
2. 宿主应用 iam-session `whiteList` 放行 `/d/**`（公开跳转免鉴权）
3. 管理端页面位于 sh-mdm-ui `src/views/micro/config/shorturl/`（短链管理 + 统计查看），菜单需在权限系统配置

## 注意事项

1. 短码不回收复用：删除为逻辑删除，`uk_short_code(short_code, deleted)` 保证已删短码不会被新短链占用
2. 停用/改目标/删除即时生效依赖缓存清除：三个管理端写操作与创建短链成功落库后均会删除对应短码缓存（含负缓存），清除失败仅记日志不影响写操作；下一次跳转回源取最新状态
3. `su_visit_log` 随访问持续增长，无自动清理，量级大时需按 `create_time` 归档清理
4. 统计 UV 按 IP 口径（`COUNT(DISTINCT ip)`），同一 IP 多人访问计为 1；统计 PV 为明细行数（`COUNT(*)`），`su_link.visit_count` 为列表展示的累计 PV
5. 访问埋点失败仅记日志不影响跳转；正缓存写入失败同样仅记日志，不影响本次跳转
6. `su_link`/`su_visit_log` 的 `create_time`/`update_time` 由数据库默认值 `CURRENT_TIMESTAMP` 填充（insert 排除时间字段），访问明细的时间统计/过滤依赖该默认值
7. 并发落库唯一索引冲突转友好提示：自定义短码报"已存在"、随机短码提示重新提交，冲突时不清缓存

**最后更新时间**: 2026-12-15
