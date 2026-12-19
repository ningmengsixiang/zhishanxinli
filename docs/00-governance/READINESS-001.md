---
project_id: zhishanxinli-v2
doc_id: READINESS-001
doc_type: READINESS
spec_version: 1.1.0
status: 已冻结
frozen_at: 2026-12-17
owner: 项目负责人
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户“全部按建议”：1.0.0 冻结；CLAR 全部确认；G2 通过
  - 0.2.0 | 2026-12-17 | 第二轮评估：WBS、API、DATA、CI 改善
  - 0.1.0 | 2026-12-17 | 首次评估
---

> 注：本文保留 1.0.0 冻结时的历史快照；最新验收进度以 docs/execution/state.json、NFR-STATUS-001.md、SOLUTION-001.md 为准。

# READINESS-001 历史快照：AI 自主开发 / 自主验证条件评估（1.0.0 已冻结；最新见 READINESS-002）

> 基线：智善心理在线 v2.0 文档 `spec_version 1.0.0`，2026-12-17 冻结。依据：full-chain-dev-docs 严格档自检 + 机器校验。

## 0. 结论

**用户已确认「全部按建议」，1.0.0 基线已冻结。** G1、G2、G3（文档级自审）、G4 通过；G5–G7 未开始。

- **可以做**：M0 工程基线（工程骨架、测试骨架、CI 实跑）；按已冻结需求建工作项。
- **不能做**：宣称全部门禁通过、宣称“可自主验收通过”。G3 未过、0 条 TC 执行、0 EVD、无应用代码。
- **必须先补**：WP-1 API 定稿（字段类型 / 必填 / 逐接口错误码 / validator）、WP-2 DATA 类型化 DDL＋迁移演练；PII 39 条需安全/法务确认。

## 1. 冻结记录

| 项 | 内容 |
| --- | --- |
| 用户确认 | 2026-12-17：对 CLOSURE-PLAN-001 §1 全部按建议 |
| spec_version | 1.0.0（草稿 0.2.0 → 冻结 1.0.0） |
| 冻结日期 | 2026-12-17 |
| CLAR | 35 条全部已确认 / 已写回 |
| 冻结对象 | 61 REQ、34 NFR、19 US、100 SC、134 TC、332 MATRIX 行（spec_version 1.0.0）、API-001、DATA-001 等 |
| 冻结后修改 | 必须走 CR（CR-001 起），不允许静默改基线 |
| 历史 | CHANGELOG 保留 0.1.0 / 0.2.0 条目 |

## 2. 门禁（full-chain-dev-docs G1–G7）

| 门禁 | 状态 | 结论依据 |
| --- | --- | --- |
| G1 文档包 | ✅ | 9 类必出 + 6 类画像触发 + 工作产物齐全 |
| G2 基线冻结 | ✅ | 用户 2026-12-17 确认“全部按建议”；1.0.0 冻结；CLAR-001–035 全确认 |
| G3 契约 | ✅ 文档级自审通过 | API required 66/66 + 127 ops 逐接口错误码 + validator pass；DATA 48 表 490 列 DDL 演练 + 回滚 + PII 39 候选分类；见 G3-CLOSURE-001 |
| G4 验收就绪 | ✅（文档级） | MATRIX 冻结为 1.0.0；每个 REQ 有核心 SC；TC 先于代码；frozen 规则 332 行 0 警告 |
| G5 对照 | N/A | 无实现，DIFF-001 未执行 |
| G6 验收 | 未开始 | result=未执行 332/332，0 EVD |
| G7 提交 | 未开始 | CI docs-check 已成功（GitHub Actions）；但无应用 PR / 无 commit 校验通过后的应用提交 |

## 3. AI 自主开发条件

| 条件 | 判定 | 证据 / 缺口 |
| --- | --- | --- |
| 可发现、可索引的文档体系 | ✅ | README / docs/README / AGENTS / PACKAGE-001 |
| 需求基线 REQ/NFR/US | ✅ 已冻结 | 61 REQ、34 NFR、19 US；CLAR 全部确认 |
| 场景 → 用例 → 矩阵 | ✅ 已冻结 | 100 SC、134 TC、332 MATRIX；check_matrix frozen 0 警告 |
| 任务可委派 | ✅ | 61/61 REQ 有 WBS 任务；TK-001–061；DCF-001 改号 T-91（用户已按建议确认） |
| 契约与数据可实现 | ⚠️ 部分 | API 字段级草稿、DATA 48/490 JSON + PII 39 + 迁移设计；缺类型评审 / 类型化 DDL |
| 执行约定 / 停止规则 / 反作弊 | ✅ | AGENTS.md、CONST-001、SUBMIT-001、RUNBOOK-001 |
| 工具与环境可运行 | ⚠️ 部分 | python3/Node/pnpm/Java 17 可用；L0 可跑；无应用测试 / DB |

## 4. AI 自主验证条件

| 条件 | 判定 | 证据 / 缺口 |
| --- | --- | --- |
| L0 文档自检可运行 | ✅ | verify_docs 153 PASS；verify_selfdev PASS；check_matrix frozen 0 警告 |
| 验收口径 | ✅ 已冻结 | 100 SC 的 Then；TC-001–134 |
| NFR 阈值 | ✅（用户按建议采用） | 34 条；CLAR-031 已确认按 TDD §8 阈值；WCAG 2.2 AA 已确认（CLAR-032） |
| 测试数据 / 时钟 / Mock | ✅ 设计 | TEST-001、RUNBOOK §7；未实现 |
| 测试代码 / 运行器 / CI | ⚠️ 部分 | CI docs-check 已跑通；无应用测试、无应用代码 |
| 证据链 EVD | ❌ | 0 条执行，0 EVD |
| 可据此宣称验收通过 | ❌ | G6 未开始；核心场景未执行 |

## 5. Go / No-Go

| 范围 | 判定 | 条件 |
| --- | --- | --- |
| M0 工程基线 | 🟡 GO（按已冻结需求） | 建工程骨架、测试骨架、CI 实跑；不越过 G3 |
| M1+ 业务开发 | ⛔ 等 G3 | 完成 WP-1/ WP-2 并经评审后；G3 通过才能实现业务 |
| 宣称“可自主验收通过” | ⛔ NO-GO | 0 EVD；须真实执行 + ACCEPT-001 |

## 6. 下一步（CLOSURE-PLAN-001 WP）

1. **WP-1**：127 ops 字段类型 / 必填 / 枚举定稿 + OpenAPI validator；逐接口错误码；AUTH_RATE_LIMITED deprecated 合并；4 行 api_id N/A；legacy TC 映射。
2. **WP-2**：48 表类型化 DDL → 测试 MySQL 8 执行 → 回滚演练 → PII 39 确认。
3. **WP-3**：M0 工程基线 → M1 首个垂直切片（SC-001–006 或 SC-009）→ EVD-001 → 回填 MATRIX → DIFF-001 → ACCEPT-001。

评估局限：文档级就绪评估；没有 EVD 不能写通过。
