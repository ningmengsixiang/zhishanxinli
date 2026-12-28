---
project_id: zhishanxinli-v2
doc_id: TASK-M11-FINANCE-EXPORT
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK048 任务卡：提现审核、财务对账与受控导出（API-ADMIN-24~27）
---

# 任务卡 M11-TK048 · 提现审核、财务对账与受控导出（API-ADMIN-24~27）

- 关联：任务登记册 TK-048（T-85-08）；API-ADMIN-24-GET/25/26/27；TC-ADMIN-09/12；PRD 6.8/6.12/6.13；SDD 5.4/7/9；EVD-165；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；字段/权限/阈值口径以 DCF-022 为准

## 范围

- **迁移 V16** `V16__zhishan_admin_finance_export.sql`：新增 `reconciliation_batch`、`reconciliation_diff`、`export_task`；`admin_role` RISK 幂等追加 `WITHDRAWAL_READ`
- **API-ADMIN-24-GET** `GET /admin/withdrawals`（WITHDRAWAL_READ）：status/timeRange/page + minAmountCent/maxAmountCent 校验与分页（pageSize=20）；items 银行卡仅开户行+后4位脱敏（不含户名/手机号/密文）；`GET /admin/withdrawals/{id}` 支持数字或单号，返回 withdrawal + counselor + wallet（余额/冻结/可提现）+ transactions（≤20）+ withdrawalHistory（≤10）
- **API-ADMIN-25** `POST /admin/withdrawals/{id}/review`（WITHDRAWAL_REVIEW）：decision∈APPROVE/REJECT；REJECT 必填 reasonCode+note（400 REVIEW_REASON_REQUIRED）；非 PENDING/stage 非法 409 REVIEW_STATE_CONFLICT；大额初审转 SECOND，复核仅 SUPER_ADMIN 且不得与初审同人（403 AUTH_FORBIDDEN / WALLET_SAME_REVIEWER）；复用 WalletService.review 执行 Mock 打款/释放冻结；写 WITHDRAWAL_REVIEW 审计
- **API-ADMIN-26** `GET /admin/finance/reconciliation`（RECONCILIATION_READ）：channel∈ALL/WECHAT/ALIPAY、period 缺省上海今天，支持 `yyyy-MM-dd`（DAY）与 `yyyy-MM`（MONTH，不晚于今天）；按日×渠道幂等懒生成批次（Mock 渠道账单=本地账，差异 0 可复现），支持三类差异清单；返回 summary/batches/diffs
- **API-ADMIN-27** `POST /admin/exports`（EXPORT + 分报表读权限）：reportType∈DASHBOARD/RECONCILIATION/REVIEW_STATS；reason 必填≤500；filters 对象或 JSON 串≤2000；5 次/分钟限流 429；同步生成带水印（姓名(账号)+时间）+原因 CSV，最大 10000 行截断；落 export_task（task_no=`EX{yyyyMMdd}{id6}`）与 EXPORT 审计
- **装配**：`AdminFinanceService`、`AdminFinanceController`、`AdminFinanceMapper`、`AdminReconBatchRow`、`AdminReconDiffRow`、`AdminExportTaskRow`、`AdminBillItem`、`ChannelBillGateway`、`MockChannelBillGateway`；`ZhishanAdminConfiguration` 注册 Bean
- **测试**：`AdminFinanceTest`（5，MockMvc + Mockito）+ `AdminPersistenceIT` 5b-8 真实 MySQL/HTTP 断言（含造数清理）；`m0-smoke.yml` 登记 `AdminFinanceTest`、IT 描述改 Flyway V1→V16

## 非目标

- 不实现 TK-049~050 与 TK-051~061；不新增 API op/错误码/审计枚举；冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX）不改（差异 DCF-022）
- 不接入真实支付渠道账单/打款（MockPayoutGateway / MockChannelBillGateway 占位，后续 CR 替换适配器）
- 不提供导出文件下载/查询 op（API-001 无对应 op，导出结果在 `POST /admin/exports` 响应 content 中同步返回；异步任务与下载外链留后续 CR）
- 不实现财务负责人独立角色（复核权收敛至 SUPER_ADMIN）；不改 M7 钱包默认阈值（50000 分）

## 交付物

`admin/{AdminFinanceService,AdminFinanceController,AdminReconBatchRow,AdminReconDiffRow,AdminExportTaskRow,AdminBillItem,ChannelBillGateway,MockChannelBillGateway}.java`、`admin/mapper/AdminFinanceMapper.java`、`db/migration/V16__zhishan_admin_finance_export.sql`、`ZhishanAdminConfiguration`、`m11/{AdminFinanceTest,AdminPersistenceIT}.java`、`.github/workflows/m0-smoke.yml`、`EVD-165/`、DCF-022。

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=AdminPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-165：全量 88 类 525 tests 0 failures；L3 13 个 IT 共 17 tests；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-048 → 已完成；下一步 TK-049 系统配置 → TK-050 看板口径/受控导出 → E2E/合规 TK-051~061
