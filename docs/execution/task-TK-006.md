---
project_id: zhishanxinli-v2
doc_id: TASK-TK-006
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-27
changelog:
  - 1.1.0 | 2026-12-27 | 建立 TK-006 第一批任务卡：登录注册真实实现（验证码/微信/小程序/退出）
---

# 任务卡 TK-006 · 用户登录注册（第一批：验证码 / 微信 / 小程序授权 / 退出）

- 关联：TK-006 / T-10-01；REQ-002；SC-001–SC-004；TC-001–TC-004；API-AUTH-01–05；spec_version 1.1.0
- 依赖：TK-002 公共底座（第二批）

## 范围

- `com.ruoyi.zhishan.auth` 真实服务层
  - `AppUser`（ACTIVE / FROZEN / CANCELED）、`UserStore` + `InMemoryUserStore`
  - `LoginLogStore`（只写 phone_hash，不落明文手机号）、`ConsentStore`
  - `SmsCodeService`：300s 有效、60s 重发间隔、同手机号连续 5 次错误后 15 分钟内不再校验验证码（429）
  - `WechatAuthPort` / `MiniappPhonePort` 端口接口 + 默认 Mock 适配器（ADR-001：第三方适配器隔离，默认 Mock）
  - `AppAuthService`：发码、验证码登录自动注册、微信登录、小程序手机号授权登录、退出登录
- `ZhishanAuthController` 改为真实实现，统一 `ApiResponse` + `ApiExceptionHandler` + `TraceIdFilter`
  - `POST /api/v1/app/auth/sms/send`（API-AUTH-01）
  - `POST /api/v1/app/auth/login/sms`（API-AUTH-02；兼容别名 `/login`，见 DCF-002）
  - `POST /api/v1/app/auth/login/wechat`（API-AUTH-03）
  - `POST /api/v1/app/auth/login/miniapp-phone`（API-AUTH-04）
  - `POST /api/v1/app/auth/logout`（API-AUTH-05）
- 响应字段：`token` / `accessToken`、`expiresIn`、`isNew`、`home`、`profileGuide`、`loginLogCount`、`user{id,nickname,isNew}`

## 非目标

- 不接真实短信网关 / 微信开放平台（Mock 适配器）
- 不实现 TK-007 注销申请 / 个人资料（SC-005、SC-006 仍沿用原领域切片证据）
- 不接 MySQL 持久化（store 先内存实现，接口稳定后替换 MyBatis）
- 不修改 MATRIX 冻结行

## 验收命令

```bash
cd backend && mvn -q -pl ruoyi-admin -am -Dtest=ZhishanAuthControllerTest,AppAuthServiceTest,AuthContextAndGuardTest -Dsurefire.failIfNoSpecifiedTests=false test
```

## 证据

- docs/99-assets/evidence/EVD-143/