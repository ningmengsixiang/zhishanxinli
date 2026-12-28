---
project_id: zhishanxinli-v2
doc_id: TASK-M11-REVIEW-QUEUE
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK044 任务卡：审核队列（API-ADMIN-09~11）
---

# 任务卡 M11-TK044 · 审核队列（API-ADMIN-09~11）

- 关联：任务登记册 TK-044；API-ADMIN-09/10/11；TC-045/046/047/053/058/062/063/TC-ADMIN-01；PRD 6.3–6.5；EVD-161；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；字段/权限/状态口径以 DCF-018 为准

## 范围

- **API-ADMIN-09** `GET /admin/reviews`（REVIEW_READ）：targetType/status/page，兼容 type/id（工作台链接）；统一认证/专业信息/执业档案/商品/内容队列；items/total/page/pageSize/hasMore/slaDueAt/generatedAt；SLA 48h/24h + overdue
- **API-ADMIN-10** `GET /admin/reviews/{id}`（REVIEW_READ）：复合 id；review + snapshot（去 idNumberCipher）+ signedUrls（5 分钟 expiresAt/水印「仅供审核」/reviewSign）+ history（review_log）
- **API-ADMIN-11** `POST /admin/reviews/{id}/decision`（REVIEW_WRITE）：APPROVE/REJECT；REJECT 需 reasonCode + note≥10 字；重复/过期 409 REVIEW_STATE_CONFLICT；认证/档案/商品复用既有服务，内容 PUBLISHED/OFFLINE 并落 review_task/review_log；审计 REVIEW_APPROVE/REVIEW_REJECT
- **装配**：`AdminReviewService`、`AdminReviewController`、`AdminReviewMapper`、`AdminReviewItem`；`ZhishanAdminConfiguration` 注册 Bean
- **测试**：`AdminReviewTest`（5，Mockito 隔离业务服务 + 假 Mapper）+ `AdminPersistenceIT` 扩展真实 MySQL/HTTP 断言；`m0-smoke.yml` 单测列表登记 `AdminReviewTest`

## 非目标

- 不实现 TK-045~050；不新增表/迁移/op/错误码；不改冻结契约（差异 DCF-018）
- 不改既有业务域审核逻辑（复用 certify/profile/product 服务及其 review_task/review_log）

## 交付物

`admin/{AdminReviewService,AdminReviewController,AdminReviewItem}.java`、`admin/mapper/AdminReviewMapper.java`、`ZhishanAdminConfiguration`、`m11/{M11Fakes,AdminReviewTest,AdminPersistenceIT}.java`、`.github/workflows/m0-smoke.yml`、`EVD-161/`、DCF-018。

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=AdminPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-161：全量 84 类 505 tests 0 failures；L3 13 个 IT 共 17 tests；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-044 → 已完成；下一步 TK-045 商品内容测评管理 → TK-046~050 → E2E/合规 TK-051~061
