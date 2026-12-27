---
project_id: zhishanxinli-v2
doc_id: TASK-TK-002
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-27
changelog:
  - 1.1.0 | 2026-12-27 | 建立 TK-002 第二批任务卡：鉴权与角色上下文、资源归属校验
---

# 任务卡 TK-002 · 公共底座（第二批：鉴权与角色上下文 + 资源归属校验）

- 关联：TK-002 / T-00-02；REQ-002（公共底座，被全部 TC 覆盖）；spec_version 1.1.0
- 依赖：TK-002 第一批（ApiResponse / TraceIdFilter / ApiExceptionHandler / PageResult / IdempotencyStore，EVD-142）

## 范围

- `com.ruoyi.zhishan.common.auth`
  - `AuthContext`（userId / role / token）与 `AuthContextHolder`（请求级 ThreadLocal）
  - `AppTokenService`：HMAC-SHA256 签名令牌，载荷 `uid|role|exp|jti`，7 天有效期，支持撤销
  - `AuthContextFilter`：`/api/v1/**` 解析 `Authorization: Bearer`，写入上下文；非 `/api/v1/app/auth/**` 未登录返回 403 `AUTH_FORBIDDEN`
  - `AccessGuard`：`requireRole`（角色校验）、`requireOwner` / `requireOwnerOrRole`（资源归属校验）
- `ZhishanAuthConfiguration`：AppTokenService / AuthContextFilter（`/api/v1/*`）Spring 装配
- `SecurityConfig`：`/api/v1/**` 交由 `AuthContextFilter` 统一鉴权（移动端 token 域，与管理端 RuoYi JWT 隔离）

## 非目标

- 不接 Redis / MySQL 持久化（令牌撤销集合与用户 store 先内存实现）
- 不实现管理端 `AdminRoleType` 权限点与 `@PreAuthorize`
- 不修改冻结文档与 MATRIX 行

## 验收命令

```bash
cd backend && mvn -q -pl ruoyi-admin -am -Dtest=AuthContextAndGuardTest,ApiFoundationTest -Dsurefire.failIfNoSpecifiedTests=false test
```

## 证据

- docs/99-assets/evidence/EVD-143/