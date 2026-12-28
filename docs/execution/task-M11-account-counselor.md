---
project_id: zhishanxinli-v2
doc_id: TASK-M11-ACCOUNT-COUNSELOR
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK043 任务卡：用户与咨询师管理（列表/详情/状态处置/审计）
---

# 任务卡 M11-TK043 · 用户与咨询师管理（API-ADMIN-04~08）

- 关联：任务登记册 TK-043；API-ADMIN-04/05/06/07/08；TC-064、TC-065、TC-ADMIN-01；PRD 6.3、6.4；EVD-160；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；字段/权限/状态口径以 DCF-017 为准

## 范围

- **API-ADMIN-04** `GET /admin/users`（USER_READ）：keyword/phoneSuffix/status/page；items 脱敏 phoneMasked；total/page/pageSize=20/hasMore
- **API-ADMIN-05** `GET /admin/users/{id}`（USER_READ）：user + orders/assessments/evaluations（total+items≤20）+ loginLogs≤20；不存在 400「用户不存在」
- **API-ADMIN-06** `POST /admin/users/{id}/status`（USER_WRITE）：action FREEZE/UNFREEZE、reasonCode≤64、reasonNote≤255；状态迁移校验 409 REVIEW_STATE_CONFLICT；frozen_reason=`reasonCode:reasonNote`；USER_FREEZE/USER_UNFREEZE 审计含 before/after/trace
- **API-ADMIN-07** `GET /admin/counselors`（COUNSELOR_READ）：certType 六类（APPROVED 过滤）/accountStatus（ACTIVE/RESTRICTED/FROZEN）/page；items 含 certs 摘要；`GET /admin/counselors/{id}` 返回 counselor + tabs 7 项 + certs/profileItems/products/orders/evaluations/wallet；不存在 400「咨询师不存在」
- **API-ADMIN-08** `POST /admin/counselors/{id}/restrict`（USER_WRITE）：action RESTRICT/UNRESTRICT/FREEZE/UNFREEZE；状态迁移校验 409；COUNSELOR_RESTRICT 审计 detail{subAction,reasonCode,reasonNote,before,after}
- **装配**：`AdminAccountService`、`AdminAccountController`、`AdminAccountMapper`、`AdminAppUserRow`；`AdminService.recordAudit`；`ZhishanAdminConfiguration` 注册 Bean
- **测试**：`AdminAccountTest`(5) + `AdminPersistenceIT` 扩展真实库用户/咨询师管理断言；`m0-smoke.yml` 单测列表登记 `AdminAccountTest`

## 非目标

- 不实现 TK-044~050；不新增表/迁移/op/错误码；不改冻结契约（差异 DCF-017）
- 订单/派单域对 RESTRICTED 接单拦截的读取校验在对应域后续切片补强

## 交付物

`admin/{AdminAccountService,AdminAccountController,AdminAppUserRow}.java`、`admin/mapper/AdminAccountMapper.java`、`AdminService.recordAudit`、`ZhishanAdminConfiguration`、`m11/{M11Fakes,AdminAccountTest,AdminPersistenceIT}.java`、`.github/workflows/m0-smoke.yml`、`EVD-160/`、DCF-017。

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=AdminPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-160：全量 83 类 500 tests 0 failures；L3 13 个 IT 共 17 tests；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-043 → 已完成；下一步 TK-044 审核队列 → TK-045~050 → E2E/合规 TK-051~061
