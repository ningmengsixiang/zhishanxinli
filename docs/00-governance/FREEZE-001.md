---
project_id: zhishanxinli-v2
doc_id: FREEZE-001
doc_type: FREEZE-RECORD
spec_version: 1.0.0
status: 已冻结
frozen_at: 2026-12-17
owner: 项目负责人
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 记录 0.2.0→1.0.0 的用户确认、冻结范围、校验结果与后续 CR 规则
---

# FREEZE-001 冻结记录

| 字段 | 内容 |
| --- | --- |
| 冻结版本 | spec_version 1.0.0 |
| 冻结日期 | 2026-12-17 |
| 用户确认 | 对 CLOSURE-PLAN-001 §1 回复：**全部按建议** |
| 上一版 | 0.2.0（草稿，未冻结） |
| 范围 | 所有基线文档与工作产物、39 个 .feature、MATRIX.csv 332 行、API-001.openapi.yaml 等 |
| CLAR | CLAR-001–035 全部已确认 / 已写回 |
| 变更规则 | 冻结后任何修改走 CR（CR-001 起）并升版；不得静默改基线 |

## 用户确认的 6 项默认

1. CLAR-030：把 0.2.0 冻结为 1.0.0。
2. CLAR-029：追认 T-91-01–05 改号。
3. CLAR-033/034：接受 15 个补全 SC 与 @req 语义映射。
4. CLAR-031：采用 TDD §8 的 P95 / 容量为验收阈值。
5. CLAR-032：采用 WCAG 2.2 AA。
6. 错误码：保留 COMMON_RATE_LIMITED，AUTH_RATE_LIMITED 标 deprecated（将在 WP-1 落实）。

## 冻结操作与校验

- 全部 md 的 frontmatter：spec_version=1.0.0，status=已冻结，frozen_at=2026-12-17；旧 0.2.0 / 0.1.0 changelog 保留。
- 全部 feature：`# spec_version: 1.0.0`，`# status: 已冻结`。
- MATRIX.csv 332 行：spec_version 1.0.0。
- API-001：info.version=1.0.0，x-spec-version=1.0.0，x-status=已冻结。
- 校验：`verify_docs.py`（153 项 PASS）；`verify_selfdev.py`（PASS）；`check_matrix.py --stage frozen --version 1.0.0`（332 行 0 警告）。
- git tag：`v1.0.0-docs`（随冻结提交）。

## 冻结后门禁

- G1 ✅；G2 ✅（1.0.0 已冻结）；G4 ✅（文档级）；**G3 ⚠️ 未通过**（WP-1 API 定稿、WP-2 DATA 类型化/迁移未完成）；G5–G7 未开始（0 EVD、无应用代码）。
- 不可把冻结等同于“验收通过”。G3 通过必须完成 WP-1 / WP-2；G6 通过必须先有真实 EVD。

## 后续

- 按 CLOSURE-PLAN-001 的 WP-1 → WP-2 → WP-3 执行。
- 任何冻结后改动：CR 记录 → 影响分析 → 用户/负责人批准 → 升 1.x MINOR / 2.x MAJOR → 更新 MATRIX → 实现 → 复验。
