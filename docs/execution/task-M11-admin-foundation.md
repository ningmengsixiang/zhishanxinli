---
project_id: zhishanxinli-v2
doc_id: TASK-M11-ADMIN-FOUNDATION
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK041 任务卡：运营端账号、角色、RBAC、登录安全与审计日志底座
---

# 任务卡 M11-TK041 · 管理端账号/角色/RBAC/登录安全/审计底座

- 关联：任务登记册 TK-041（T-85-01，优先级 P0）；API-ADMIN-01/02、API-ADMIN-30、API-ADMIN-31、API-ADMIN-32；TC-ADMIN-01/02/11；PRD 6.1/6.11/6.13/8.6；SDD §2 `AdminRoleType`/`AdminAuditAction`；EVD-158；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；index-only-draft 字段与本地验证码头、admin 表结构以 DCF-015 为准

## 范围

- **V13 迁移**：`V13__zhishan_admin.sql` 建 `admin_role`（uk code）、`admin_user`（uk login_name、idx role_id）、`admin_audit_log`（idx created_at,id / action,created_at / admin_name,created_at）、`admin_login_log`（idx login_name,created_at）；预置 6 角色（SUPER_ADMIN `*`、OPERATOR、REVIEWER、CS、FINANCE、RISK）与初始超管 `admin`（PBKDF2WithHmacSHA256 120000 迭代，登录密码 `Admin@123456`）
- **鉴权链路**：`/admin/**` 在 SecurityConfig 放行后由 `AdminAuthFilter` 统一鉴权（除 `/admin/auth/login`）；`AdminTokenService` 独立 secret（`token.secret + ":admin"`）8h 有效，退出撤销；用户 token 与管理端 token 互不通用；`AdminContextHolder` ThreadLocal
- **API-ADMIN-01/02**：`POST /admin/auth/login`（验证码本地固定 `8888`，非 8888 或缺失 400 COMMON_PARAM_INVALID「验证码错误」/字段必填；未知账号/密码错 403 AUTH_FORBIDDEN「账号或密码错误」；连续 5 次错密锁 15 分钟并返回 403「账号已锁定 15 分钟」，锁定期间正确密码仍拒绝；DISABLED 账号 403「账号已禁用」；成功返回 adminToken/admin/menus）；`POST /admin/auth/logout`；`GET /admin/auth/me`；登录成功/失败写 `admin_login_log` 与 `admin_audit_log`（LOGIN，含 traceId），退出写 LOGOUT
- **API-ADMIN-30**：`GET /admin/audit-logs`（AUDIT_READ；action∈AdminAuditAction 非法 400「action 不合法」；adminName 过滤；cursor=a:<offset> PAGE_SIZE=20 返回 items/total/pageSize/hasMore/nextCursor；非法 cursor 400）
- **API-ADMIN-31**：`GET /admin/admins`（ADMIN_READ，cursor=u:<offset>）；`POST /admin/admins`（ADMIN_WRITE；loginName≤64、password≥8、displayName≤64、roleCode 存在；重复 400「登录名已存在」；PBKDF2 哈希）；`POST /admin/admins/{id}/status`（ADMIN_WRITE；ACTIVE/DISABLED、reason≤255、不能禁用当前登录账号 400、不存在 400「管理员不存在」）；写 ROLE_UPDATE 审计
- **API-ADMIN-32**：`GET /admin/roles`（ADMIN_READ，cursor=r:<offset>）；`POST /admin/roles`（ROLE_WRITE；code 大写 1-32、name≤64、permissions 数组≤64 去重；重复 400「角色编码已存在」）；`PUT /admin/roles/{id}/permissions`（ROLE_WRITE；不存在 400「角色不存在」、缺 permissions 400）；写 ROLE_UPDATE 审计
- **RBAC**：`AdminService.requirePermission` 校验 `*` 或权限点；CS 角色无 `CONFIG_*`/`ADMIN_*`/`AUDIT_READ`，访问 `/admin/audit-logs`、`/admin/admins` 返回 403；菜单按权限映射（12 项，CS 仅 3 项）
- **测试**：新增 `com.ruoyi.zhishan.m11` `M11Fakes` + `AdminFoundationTest`(5) + `AdminPersistenceIT`(1)；`scripts/verify-l3.sh`、`.github/workflows/m0-smoke.yml` 登记；全量 81 类 490 tests

## 非目标

- 不实现业务管理接口（TK-042~050：看板/用户/咨询师/审核/订单/工单/提现/配置/看板导出）
- 不做真实图形验证码/短信/SSO；本地验证码固定 8888（DCF-015）
- 不新增错误码（沿用 30 码）；不改冻结文档（差异 DCF-015）
- 不做管理员自助改密/找回密码（API-001 无对应 op，后续按需）

## 交付物

`V13__zhishan_admin.sql`；`admin/`（AdminController、AdminService、AdminAuthFilter、AdminTokenService、AdminContextHolder、AdminPasswordHasher、AdminUserRow/AdminRoleRow/AdminAuditLogRow、mapper/AdminMapper、ZhishanAdminConfiguration）；`SecurityConfig` 放行 `/admin/**`；`m11/` 测试；`scripts/verify-l3.sh`、CI workflow；`EVD-158/`；DCF-015。

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=AdminPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-158：全量 81 类 490 tests 0 failures；L3 13 个 IT 共 17 tests；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-041 → 已完成；下一步 TK-042（工作台待办聚合/概览指标/待办跳转）→ TK-043~050