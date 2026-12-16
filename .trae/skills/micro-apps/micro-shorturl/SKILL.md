---
name: "micro-shorturl"
description: "短网址模块。短链生成（同目标复用/自定义短码/冲突升位）、公开跳转 /d/*（正负缓存/惰性过期/404 单文案防猜测）、PV/UV 访问统计、管理端。修改 micro-shorturl 包下代码时触发。"
---

# Micro-ShortUrl 模块

## 1. 适用场景

- 业务方需要将长链接转换为短链接（`/d/{shortCode}`）用于营销/分享
- 需要按业务分类（bizType）或按短码统计访问 PV/UV 与访问明细
- 需要管理短链（编辑目标地址/停用启用/删除）
- 修改 `com.wkclz.micro.shorturl` 包下任何代码时触发

## 2. 架构概览

```
宿主应用 ── ShortUrlApi.create(ShortUrlCreateReq) ──→ SuLinkService（创建复用/冲突升位）
用户 ── GET /d/{shortCode} ──→ RedirectRest ──→ RedirectService（正负缓存/回源/失效判断/埋点）
                                                  → 302 Location: targetUrl 或 404 单一文案
管理端 ── SuLinkRest（link 分页/详情/更新/状态/删除）
        SuStatRest（stat/summary 聚合、stat/page 明细）
```

数据表：`su_link`（短链主表，`uk_short_code(short_code, deleted)`）、`su_visit_log`（访问明细，`idx_code_time(short_code, create_time)`）。

## 3. API 清单

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/micro-shorturl/link/page` | 短链分页（短码精确/关键字模糊/分类/状态/过期过滤） |
| GET | `/micro-shorturl/link/info` | 短链详情（附带完整短链地址） |
| POST | `/micro-shorturl/link/update` | 修改目标地址/备注（乐观锁），成功后清缓存 |
| POST | `/micro-shorturl/link/status` | 启用/停用，成功后清缓存 |
| POST | `/micro-shorturl/link/remove` | 逻辑删除（id/ids），删除后逐个清缓存 |
| GET | `/micro-shorturl/stat/summary` | PV/UV 聚合，groupBy=code 按短码 / bizType 按分类，支持时间范围 |
| GET | `/micro-shorturl/stat/page` | 访问明细分页（IP/UA/Referer） |
| GET | `/d/{shortCode}` | 公开跳转（免鉴权），302 重定向；未命中 404 |

## 4. 核心机制要点

- **短码字符集**：32 字符去易混淆 `o`/`l`/`0`/`1`（`ShorturlConstants.CHARSET`）
- **随机短码**：SecureRandom 生成，默认 6 位（`micro-shorturl.code-length` 可配 6~8）；同长度冲突 5 次（`RETRY_PER_LENGTH`）自动升位至 8 位，8 位仍冲突报错
- **自定义短码**：6~16 位，冲突直接报错（`ValidationException`），不自动重试
- **大小写不敏感**：生成/查询统一转小写（`ShortCodeHelper.normalize`）+ 列 collation `utf8mb4_unicode_ci`
- **防重复复用**：同 `bizType + targetUrl` 存在启用（ENABLED）未过期短链则直接复用
- **有效期**：默认 `2099-12-31 23:59:59`（`MAX_EXPIRE_TIME`）；跳转时惰性判断过期，无定时任务
- **缓存**：key `micro-shorturl:code:{code}`；正缓存 JSON TTL 1h，负缓存 `"N"` TTL 300s 防穿透；损坏缓存按未命中处理
- **404 单一文案**："链接不存在或已失效"，不区分不存在/过期/停用，防枚举猜测
- **访问埋点**：写 `su_visit_log`（IP/UA/Referer）+ `su_link.visit_count` 累加，失败仅记日志不影响跳转
- **失效判断**：非启用状态或已过过期时间 → 写负缓存返回 null

## 5. 使用示例

```java
@Autowired ShortUrlApi shortUrlApi;

// 生成短链（同目标复用；有效期默认长期）
ShortUrlCreateReq req = new ShortUrlCreateReq();
req.setTargetUrl("https://example.com/activity/landing");
req.setBizType("marketing");                          // 可选，仅统计维度
ShortUrlCreateResp resp = shortUrlApi.create(req);
// resp.getShortUrl() / resp.getShortCode() / resp.getExpireTime()

// 自定义短码（冲突直接报错）
req.setCustomCode("spring2027");
```

```bash
# 统计汇总（按短码聚合，时间范围过滤）
GET /micro-shorturl/stat/summary?groupBy=code&timeFrom=2026-12-01 00:00:00&timeTo=2026-12-15 23:59:59

# 跳转
GET /d/ab3k9x   → 302 Location: https://example.com/activity/landing
GET /d/notexist → 404 text/html 单一文案
```

## 6. 配置与部署要求

| 配置 | 默认值 | 说明 |
|------|--------|------|
| `micro-shorturl.domain` | 无 | 短链域名如 `https://s.example.com`，未配置回退请求 Host |
| `micro-shorturl.code-length` | 6 | 随机短码起始长度，冲突自动升位至 8 |

部署：

1. 执行 `micro-shorturl/docs/ddl.sql` 建表
2. 宿主应用 iam-session `whiteList` 放行 `/d/**`
3. 管理端页面在 sh-mdm-ui `src/views/micro/config/shorturl/`，菜单需在权限系统配置

## 7. 常见问题

| 问题 | 说明 |
|------|------|
| 停用后仍能跳转 | 停用/改目标/删除成功后会清缓存即时生效；若手工改库需自行清 Redis key `micro-shorturl:code:{code}` |
| 短码会被复用吗 | 不会。删除为逻辑删除，唯一索引含 deleted，已删短码不回收 |
| UV 与 PV 差异 | UV 按 `COUNT(DISTINCT ip)` 口径，PV 为明细行数；`visit_count` 为累计 PV |
| 明细表增长 | `su_visit_log` 无自动清理，量大时按 `create_time` 归档 |
| ShortUrlApi 注入失败 | 检查 `ShorturlAutoConfig` 是否被扫描，确认 `@ComponentScan` 包路径与 imports 注册 |
