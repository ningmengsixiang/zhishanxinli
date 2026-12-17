---
project_id: zhishanxinli-v2
doc_id: SUBMIT-001
doc_type: SUBMIT
spec_version: 1.0.0
status: 已冻结
frozen_at: 2026-12-17
owner: 技术管理
updated_at: 2026-12-17
changelog:
  - 1.0.0 | 2026-12-17 | 用户确认“全部按建议”：冻结 1.0.0；CLAR-029–035 已确认
  - 0.2.0 | 2026-12-17 | 第二轮：仓库接入；G3 字段级契约 / 数据清单 / PII / 迁移；WBS 闭合；api_id 回填；CI
  - 0.1.0 | 2026-12-17 | 首次建立提交规范（Conventional Commits、PR 必填、CI、默认只开 PR 不自动合并）
---

# SUBMIT-001 提交规范

## 1. 分支与提交

- 开发分支命名：`feat/REQ-008-order-pay`、`fix/REQ-010-slot-lock`、`docs/MATRIX-001`；禁止直接推 main。
- 提交格式（Conventional Commits 1.0.0）：`<type>(<scope>): <summary>`。type ∈ feat / fix / docs / test / refactor / perf / chore / build / ci / revert；scope 例：user、order、im、admin、payment、docs、test。
- 提交正文必须写：`Refs: REQ-008, SC-009, TC-009`（可多个）；涉及不变量写 `INV-xx`；写 `spec_version: 1.0.0`。
- 示例：`feat(order): 创建咨询订单并锁定时段`，正文 `Refs: REQ-008, SC-009, TC-009; spec_version: 1.0.0`。
- 任务提交必须关联 TK（或原 T- id，但 T-90-01~03 冲突 ID 不得使用，见 DCF-001）。

## 2. PR / MR 必填字段

| 字段 | 要求 |
| --- | --- |
| spec_version | 必填；与当前基线一致；不得用 -draft 通过冻结验收 |
| 覆盖的 REQ / SC | 必填；列出 ID；带此提交的 diff 对应关系 |
| 测试与契约证据 | 必填：命令、退出码、通过 / 失败计数、EVD 路径 |
| INV | 涉及的不变量及结果 |
| 影响面 | 影响的模块 / 接口 / 数据 / UI |
| 回滚方案 | 可执行的回滚步骤或开关 |
| 任务 | TK / 原 T id；不得引用未决冲突 ID |
| 未决与风险 | 未关 CLAR / 风险 / 豁免 |

## 3. CI 最低检查（待接线）

| 检查 | 命令 | 阻断 |
| --- | --- | --- |
| 文档自检 | `python3 docs/verify_docs.py` | 是 |
| 体系自检 | `python3 docs/verify_selfdev.py` | 是 |
| 矩阵冻结检查 | `python3 docs/03-quality/tools/check_matrix.py docs/03-quality/MATRIX.csv --docs docs --stage frozen --version 1.0.0`（冻结后） | 是 |
| 前端 / 后端静态 | `pnpm lint && pnpm typecheck` | 是 |
| 单测 / 集成 / 契约 | `pnpm test:unit` / `pnpm test:integration` / `pnpm test:contract` | 是 |
| 流程 / E2E / 视觉 | `pnpm test:e2e` / `pnpm test:visual` | 是 |
| 图灵标准 | `pnpm verify:turing` | 是（或 ADR 豁免） |
| 构建 | `pnpm build` | 是 |

现状：除文档自检外，上述命令在当前仓库不存在（无应用 repo/CI），属 M0 阻塞项。

## 4. 自动提交 / 自动合并许可

- 默认：**只创建 PR / 提交说明，不自动合并**。
- 自动合并必须同时：用户事先明确书面授权；spec_version 一致；所有核心场景 TC 通过；CI 全绿；无高危安全问题；无未关闭 P0/P1 缺口；未触发禁止合并条件（资金/权限/隐私/审计类豁免不可用）。
- 没有上述授权时，AI 不得合并、不得 force-push、不得删改历史证据。

## 5. 证据引用

- 每条通过/失败行写 `evd_id`（EVD-xxx），文件在 docs/99-assets/evidence/EVD-xxx-*.*；提交正文直接引用。
- EVD 至少包含：commit/build、环境、执行时间、执行人、步骤 / 命令、预期与实际、证据路径。
- 失败证据同样保留，不改写。

## 6. 禁止事项

- 禁止只改测试让结果变绿；禁止删除失败 SC/TC；禁止放宽断言；禁止用 mock 替换被测逻辑；禁止直接改库绕过状态机或接口；禁止伪造命令输出。
- 禁止在 spec_version 未升版时修改冻结文档；禁止修改冻结历史矩阵行。
- 失败时先读断言与堆栈；同因连续 3 轮失败熔断留证。

## 7. 校验状态

1.0.0：verify_docs / verify_selfdev / check_matrix 可运行；PR 模板、docs-check workflow、verify.sh 已落；本地 commit 0a84132；commitlint / 应用 CI 未实跑。
