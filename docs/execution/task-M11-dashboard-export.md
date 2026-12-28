---
project_id: zhishanxinli-v2
doc_id: TASK-M11-DASHBOARD-EXPORT
doc_type: TASK-CARD
spec_version: 1.1.0
status: 草稿
owner: 技术负责人
updated_at: 2026-12-28
changelog:
  - 1.1.0 | 2026-12-28 | 建立 M11-TK050 任务卡：运营数据看板、指标口径、权限数据范围与受控导出（API-ADMIN-03 / API-ADMIN-27 扩展）
---

# 任务卡 M11-TK050 · 运营数据看板、指标口径、权限数据范围与受控导出

- 关联：任务登记册 TK-050（T-85-10）；API-ADMIN-03（GET /admin/dashboard）、API-ADMIN-27（POST /admin/exports DASHBOARD）；TC-ADMIN-13；PRD 6.10/6.13；DCF-024；EVD-167；spec_version 1.1.0
- 事实源：API-001 为唯一契约事实源（DCF-002）；本卡不新增 API op/迁移/固定错误码/审计枚举，差异与口径以 DCF-024 为准

## 范围

- **API-ADMIN-03** `GET /admin/dashboard`：原有 `type/urgency` 之外新增 optional 查询参数 `range`（TODAY/7D/30D/CUSTOM，默认 TODAY）、`from`/`to`（yyyy-MM-dd；CUSTOM 必填、from≤to、to≤今天、跨度≤366 天）、`bizType`（CONSULT/LISTENING）、`serviceMode`（TEXT/VOICE/VIDEO）、`channel`（支付渠道 WECHAT/ALIPAY；PRD「App/小程序」客户端渠道当前无数据字段，不伪造）；非法参数 400 COMMON_PARAM_INVALID
- **指标口径（服务端同源）**：保留旧字段 overview.today*/todos/todoSummary/entries/generatedAt；新增 `range`/`filters`/`metrics`/`boards`/`restrictedBoards`/`metricDefinitions`；14 项经营指标含 GMV、支付成功金额/订单数、客单价、取消率、退款率/退款金额/退款单数、咨询/倾听订单量、在线咨询师/倾听师、倾听接单成功率、平均首次响应时长、好评率/平均评分/评价数、提现成功率、投诉率/投诉数、新增用户等；比率 0..1 保留 4 位，分母为 0 返回 0.0 不出现 NaN/Infinity；时间窗口按 Asia/Shanghai 自然日换 [from 00:00, to+1 00:00)
- **五类专项看板（按权限裁剪）**：`orders`（ORDER_READ）、`listening`（ORDER_READ）、`counselors`（COUNSELOR_READ；TOP 咨询师需 ORDER_READ，否则 restrictedParts）、`evaluationsComplaints`（评价子块需 ORDER_READ、投诉子块需 TICKET_READ，均无则不返回该看板）、`finance`（RECONCILIATION_READ；收入/佣金/退款需 ORDER_READ，否则记 restrictedParts）；无权限看板键计入 restrictedBoards
- **角色数据范围（真实种子）**：OPERATOR 可见 orders/counselors/listening/evaluationsComplaints（finance 受限、无 withdrawalSuccessRate）；FINANCE 可见 orders/listening/finance/evaluation（counselors 受限、complaint 子块受限、无 onlineCounselors/newUsers）；仅 DASHBOARD_READ 时全部专项看板受限
- **API-ADMIN-27** `POST /admin/exports`（reportType=DASHBOARD）：filters 支持 range/from/to/bizType/serviceMode/channel（非法 400），与页面调用同一服务同一权限裁剪；CSV 在「经营概览」「待办汇总」之间追加「经营指标」「筛选范围」段，在待办后按权限追加订单/咨询师/倾听/评价/投诉/财务看板段；水印（操作人+时间+原因）、限流 5 次/分钟、行数上限 10000、export_task 与 EXPORT 审计保持不变
- **装配**：新增 `AdminDashboardMetricsMapper`（只读聚合 SQL）；扩展 `AdminDashboardService`（4 参构造 + 8 参 dashboard，保留 3 参兼容旧单测）、`AdminDashboardController`（6 个 optional 查询参数）、`ZhishanAdminConfiguration`（注入新 Mapper）、`AdminFinanceService`（DASHBOARD 导出筛选透传 + 新 CSV 段）
- **测试**：`AdminDashboardMetricsTest` 4（MockMvc + Mockito：参数校验与区间透传；OPERATOR 指标/五看板与 finance 受限；FINANCE 与最小权限裁剪；零分母 0 且无 NaN）；`AdminFinanceTest` 更新 8 参 DASHBOARD stub 并校验筛选透传；`AdminPersistenceIT` 5b-10 真实 MySQL/HTTP 断言（含历史造数与清理）；`m0-smoke.yml` 登记 `AdminDashboardMetricsTest`

## 非目标

- 不实现 TK-051~061；不新增 API op、不新增/改动固定 30 个错误码或 20 个审计动作；不新增 V18 迁移（V17 为最新）；不改冻结文档（API-001/SDD/DATA-001/ERROR-CODES-001/MATRIX）
- 不新增「客户端渠道（App/小程序）」采集字段或筛选（当前数据模型无该字段，已登记 DCF-024）
- 不新增导出文件下载/异步任务接口（API-001 无 op）；不做看板实时推送（延迟受请求即时计算保证）

## 交付物

`admin/mapper/AdminDashboardMetricsMapper.java`、`admin/{AdminDashboardService,AdminDashboardController,AdminFinanceService,ZhishanAdminConfiguration}.java`、`m11/{AdminDashboardMetricsTest,AdminFinanceTest,AdminPersistenceIT}.java`、`.github/workflows/m0-smoke.yml`、`EVD-167/`、DCF-024。

## 验收命令

```bash
./scripts/verify-all.sh
cd backend && ZHISHAN_S1_IT=true mvn -q -o -pl ruoyi-admin -am -Dtest=AdminPersistenceIT -Dsurefire.failIfNoSpecifiedTests=false test
```

## 结果

- EVD-167：全量 90 类 534 tests 0 failures；L3 13 个 IT 共 17 tests；契约 127/120/30/294+38；`VERIFY_ALL_PASS`
- TK-050 → 已完成；下一步 TK-051 全链路 E2E 与不变量巡检 → TK-052~061
