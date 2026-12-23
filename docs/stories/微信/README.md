# 微信

| 序号 | 名称 | 优先级 | 状态 | 文件 |
|------|------|--------|------|------|
| 003 | 公众号消息处理 | P0 | 已完成 | [003-公众号消息处理.md](./003-公众号消息处理.md) |
| 004 | 公众号OAuth与用户 | P1 | 已完成 | [004-公众号OAuth与用户.md](./004-公众号OAuth与用户.md) |

> 状态核对日期：2026-11-28。micro-wxmp 已实现 portal 消息入口（WxPortalRest）+ Subscribe/Msg/Menu/Scan/Unsubscribe 等 Handler + OAuth 登录（WxmpLoginRest）+ JSAPI 签名（WxSignRest）+ 客服消息/用户管理。
>
> 注：小程序能力已由独立工程 sh-miniapp 承接，相关 story（001-小程序登录与用户、002-小程序媒体管理）已于 2026-12-23 移除。
