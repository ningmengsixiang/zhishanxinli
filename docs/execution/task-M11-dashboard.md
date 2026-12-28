---
project_id: zhishanxinli-v2
doc_id: TASK-M11-DASHBOARD
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK042 任务卡：管理工作台待办聚合、今日概览指标与待办跳转
---

# 任务卡 M11-TK042 · 管理工作台（待办聚合/概览指标/跳转）

- 关联：任务登记册 TK-042（T-85-02，优先级 P0）；API-ADMIN-03 `GET /admin/dashboard`；TC-100 / TC-ADMIN-13；PRD 6.2、6.10；EVD-159；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；index-only-draft 字段、SLA 与权限裁剪口径以 DCF-016 为准

## 范围

- **API-ADMIN-03** `GET /admin/dashboard`（DASHBOARD_READ）：
  - `overview{}` 按权限裁剪：ORDER_READ→todayOrders/todayPaidAmountCent/todayPaidAmountYuan/todayRefundAmountCent/todayRefundAmountYuan；USER_READ→todayNewUsers；COUNSELOR_READ→onlineCounselors/onlineListeners；始终含 date
  - `todos[]` 聚合：CERT（counselor_cert PENDING，48h）、PROFILE（counselor_profile_item PENDING，24h）、PRODUCT（counselor_product PENDING_REVIEW，24h）、CONTENT（content_item DRAFT，24h）、TICKET（工单表待 TK-047，计数 0）、WITHDRAWAL（withdrawal PENDING，24h）、REFUND（refund_order PENDING_REVIEW，24h）、DISPATCH（dispatch_record FAILED_TIMEOUT 或 WAITING 超时，SLA=timeout_at）
  - 每条字段：todoId/type/typeLabel/targetType/targetId/title/submittedAt/slaDeadline/remainingSeconds/slaHours/urgency/urgent/overdue/link；urgency：≤0 OVERDUE、≤20% SLA URGENT、其余 NORMAL；排序 OVERDUE→URGENT→NORMAL + submittedAt 升序，最多 50 条
  - `todoSummary{}` 可见类型计数 + total/urgentCount/overdueCount
  - `entries[]` 按权限裁剪：ORDER_QUERY、REVIEW_QUEUE、TICKET_CREATE、WITHDRAWAL_REVIEW、ACCESS_APPLY、CONFIG_VIEW
  - 可选查询参数 `type`（8 类）与 `urgency`（ALL/URGENT/OVERDUE/NORMAL），非法 400「type 不合法」/「urgency 不合法」
- **权限裁剪**：REVIEW_READ→CERT/PROFILE/PRODUCT；CONTENT_READ→CONTENT；TICKET_READ→TICKET；WITHDRAWAL_READ→WITHDRAWAL；ORDER_READ→REFUND/DISPATCH 与财务指标；USER_READ→新增用户；COUNSELOR_READ→在线指标
- **装配**：新增 `AdminDashboardService`、`AdminDashboardController`、`AdminTodoRow`、`AdminDashboardMapper`；`AdminService.hasPermission`；`ZhishanAdminConfiguration` 注册 Bean；复用 `AdminAuthFilter` + `/admin/*`
- **测试**：`com.ruoyi.zhishan.m11.AdminDashboardTest`(5) + `AdminPersistenceIT` 扩展工作台真实 SQL/HTTP 断言；`m0-smoke.yml` 单测列表登记 `AdminDashboardTest`

## 非目标

- 不实现 TK-043~050 业务管理接口（用户/咨询师/审核/商品内容/订单退款/工单/提现配置/看板导出）
- 不新建表/迁移（TICKET 分组暂为 0）；不新增错误码；不改冻结契约（差异 DCF-016）
- 看板专项口径与导出归 TK-050（API-ADMIN-03 指标可复用/扩展）

## 交付物

`admin/{AdminDashboardService,AdminDashboardController,AdminTodoRow}.java`、`admin/mapper/AdminDashboardMapper.java`、`AdminService.hasPermission`、`ZhishanAdminConfiguration`、`m11/{M11Fakes,AdminDashboardTest,AdminPersistenceIT}.java`、`.github/workflows/m0-smoke.yml`、`EVD-159/`、DCF-016。

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=AdminPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-159：全量 82 类 495 tests 0 failures；L3 13 个 IT 共 17 tests；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-042 → 已完成；下一步 TK-043（用户与咨询师管理）→ TK-044~050 → E2E/合规 TK-051~061
